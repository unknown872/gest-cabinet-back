package gest_cabinet_back.service.impl;

import gest_cabinet_back.dto.UtilisateurRequestDTO;
import gest_cabinet_back.dto.UtilisateurResponseDTO;
import gest_cabinet_back.event.EmailVerificationRequestedEvent;
import gest_cabinet_back.exception.BadRequestException;
import gest_cabinet_back.model.Patient;
import gest_cabinet_back.model.EmailVerificationToken;
import gest_cabinet_back.model.Role;
import gest_cabinet_back.repository.EmailVerificationTokenRepository;
import gest_cabinet_back.repository.UtilisateurRepository;
import gest_cabinet_back.service.EmailNotificationService;
import gest_cabinet_back.service.SecureTokenUtils;
import gest_cabinet_back.service.UtilisateurService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailVerificationServiceImplTest {

    @Mock
    private UtilisateurService utilisateurService;

    @Mock
    private UtilisateurRepository utilisateurRepository;

    @Mock
    private EmailVerificationTokenRepository tokenRepository;

    @Mock
    private org.springframework.context.ApplicationEventPublisher eventPublisher;

    @Mock
    private EmailNotificationService emailNotificationService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private EmailVerificationServiceImpl emailVerificationService;

    @Test
    void registrationCreatesInactiveAccountAndSendsHashed24HourToken() {
        Patient patient = patient();
        UtilisateurResponseDTO response = new UtilisateurResponseDTO(
                patient.getId(), null, patient.getNom(), patient.getPrenom(),
                patient.getEmail(), patient.getTelephone(), true, Role.PATIENT);
        when(utilisateurService.creer(any(UtilisateurRequestDTO.class))).thenReturn(response);
        when(utilisateurRepository.findById(patient.getId())).thenReturn(Optional.of(patient));
        when(tokenRepository.save(any(EmailVerificationToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        Instant beforeRequest = Instant.now();

        UtilisateurResponseDTO created = emailVerificationService.register(new UtilisateurRequestDTO());

        assertFalse(patient.isActif());
        assertFalse(created.isActif());
        ArgumentCaptor<EmailVerificationToken> tokenCaptor =
                ArgumentCaptor.forClass(EmailVerificationToken.class);
        verify(tokenRepository).save(tokenCaptor.capture());
        EmailVerificationToken savedToken = tokenCaptor.getValue();
        assertEquals(64, savedToken.getTokenHash().length());
        assertTrue(savedToken.getExpiresAt().isAfter(beforeRequest.plusSeconds(24 * 60 * 60L - 1)));
        assertTrue(savedToken.getExpiresAt().isBefore(beforeRequest.plusSeconds(24 * 60 * 60L + 1)));

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertTrue(eventCaptor.getValue() instanceof EmailVerificationRequestedEvent);
        EmailVerificationRequestedEvent event = (EmailVerificationRequestedEvent) eventCaptor.getValue();
        assertEquals(patient.getEmail(), event.email());
        assertTrue(event.passwordSetupRequired());
        assertFalse(event.token().equals(savedToken.getTokenHash()));
    }

    @Test
    void resendIssuesNewTokenOnlyForAnUnverifiedAccountWithExistingToken() {
        Patient patient = patient();
        patient.setActif(false);
        EmailVerificationToken previousToken = new EmailVerificationToken();
        previousToken.setUtilisateur(patient);
        when(utilisateurRepository.findByEmail(patient.getEmail())).thenReturn(Optional.of(patient));
        when(tokenRepository.findByUtilisateur_Id(patient.getId())).thenReturn(Optional.of(previousToken));
        when(tokenRepository.save(any(EmailVerificationToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        emailVerificationService.resend(patient.getEmail());

        verify(tokenRepository).save(previousToken);
        verify(eventPublisher).publishEvent(any(EmailVerificationRequestedEvent.class));
    }

    @Test
    void confirmationActivatesAccountAndConsumesToken() {
        String rawToken = "one-time-email-verification-token";
        Patient patient = patient();
        patient.setActif(false);
        EmailVerificationToken verificationToken = tokenFor(patient, Instant.now().plusSeconds(60));
        when(tokenRepository.findByTokenHashForUpdate(SecureTokenUtils.hashToken(rawToken)))
                .thenReturn(Optional.of(verificationToken));

        emailVerificationService.confirm(rawToken);

        assertTrue(patient.isActif());
        verify(utilisateurRepository).save(patient);
        verify(tokenRepository).delete(verificationToken);
    }

    @Test
    void expiredTokenCannotActivateAccount() {
        EmailVerificationToken verificationToken = tokenFor(patient(), Instant.now().minusSeconds(1));
        when(tokenRepository.findByTokenHashForUpdate(any())).thenReturn(Optional.of(verificationToken));

        assertThrows(BadRequestException.class, () -> emailVerificationService.confirm("expired-token"));

        verifyNoInteractions(utilisateurRepository);
    }

    @Test
    void activationConfirmationSetsPasswordBeforeActivatingAccount() {
        String rawToken = "one-time-email-verification-token";
        String newPassword = "secure-password-25";
        Patient patient = patient();
        patient.setActif(false);
        EmailVerificationToken verificationToken = tokenFor(patient, Instant.now().plusSeconds(60));
        when(tokenRepository.findByTokenHashForUpdate(SecureTokenUtils.hashToken(rawToken)))
                .thenReturn(Optional.of(verificationToken));
        when(passwordEncoder.encode(newPassword)).thenReturn("encoded-password");

        emailVerificationService.confirm(rawToken, newPassword);

        assertEquals("encoded-password", patient.getMotDePasse());
        assertTrue(patient.isActif());
        verify(utilisateurRepository).save(patient);
        verify(tokenRepository).delete(verificationToken);
    }

    private Patient patient() {
        Patient patient = new Patient();
        patient.setId(42L);
        patient.setEmail("patient@example.com");
        patient.setPrenom("Aminata");
        patient.setNom("Diallo");
        patient.setTelephone("123456789");
        patient.setActif(true);
        return patient;
    }

    private EmailVerificationToken tokenFor(Patient patient, Instant expiresAt) {
        EmailVerificationToken token = new EmailVerificationToken();
        token.setUtilisateur(patient);
        token.setTokenHash(SecureTokenUtils.hashToken("one-time-email-verification-token"));
        token.setExpiresAt(expiresAt);
        return token;
    }
}
