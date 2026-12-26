package gest_cabinet_back.service.impl;

import gest_cabinet_back.event.PasswordResetRequestedEvent;
import gest_cabinet_back.exception.BadRequestException;
import gest_cabinet_back.model.Patient;
import gest_cabinet_back.model.PasswordResetToken;
import gest_cabinet_back.repository.PasswordResetTokenRepository;
import gest_cabinet_back.repository.UtilisateurRepository;
import gest_cabinet_back.service.EmailNotificationService;
import gest_cabinet_back.service.SecureTokenUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;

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
class PasswordResetServiceImplTest {

    @Mock
    private UtilisateurRepository utilisateurRepository;

    @Mock
    private PasswordResetTokenRepository tokenRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private EmailNotificationService emailNotificationService;

    @InjectMocks
    private PasswordResetServiceImpl passwordResetService;

    @Test
    void requestCreatesShortLivedHashedTokenOnlyForAnActiveAccount() {
        Patient patient = activePatient();
        when(utilisateurRepository.findByEmail(patient.getEmail())).thenReturn(Optional.of(patient));
        when(tokenRepository.save(any(PasswordResetToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        Instant beforeRequest = Instant.now();

        passwordResetService.requestPasswordReset(" patient@example.com ");

        ArgumentCaptor<PasswordResetToken> tokenCaptor = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(tokenRepository).save(tokenCaptor.capture());
        PasswordResetToken savedToken = tokenCaptor.getValue();
        assertEquals(64, savedToken.getTokenHash().length());
        assertTrue(savedToken.getExpiresAt().isAfter(beforeRequest.plusSeconds(30 * 60L - 1)));
        assertTrue(savedToken.getExpiresAt().isBefore(beforeRequest.plusSeconds(30 * 60L + 1)));

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertTrue(eventCaptor.getValue() instanceof PasswordResetRequestedEvent);
        PasswordResetRequestedEvent event = (PasswordResetRequestedEvent) eventCaptor.getValue();
        assertEquals(patient.getEmail(), event.email());
        assertFalse(event.token().equals(savedToken.getTokenHash()));
    }

    @Test
    void resetChangesPasswordAndConsumesToken() {
        String rawToken = "one-time-reset-token";
        Patient patient = activePatient();
        PasswordResetToken resetToken = tokenFor(patient, Instant.now().plusSeconds(60));
        when(tokenRepository.findByTokenHashForUpdate(SecureTokenUtils.hashToken(rawToken)))
                .thenReturn(Optional.of(resetToken));
        when(passwordEncoder.encode("new-password")).thenReturn("encoded-new-password");
        when(utilisateurRepository.save(patient)).thenReturn(patient);

        passwordResetService.resetPassword(rawToken, "new-password");

        assertEquals("encoded-new-password", patient.getMotDePasse());
        verify(utilisateurRepository).save(patient);
        verify(tokenRepository).delete(resetToken);
    }

    @Test
    void expiredTokenCannotChangePassword() {
        PasswordResetToken resetToken = tokenFor(activePatient(), Instant.now().minusSeconds(1));
        when(tokenRepository.findByTokenHashForUpdate(any())).thenReturn(Optional.of(resetToken));

        assertThrows(BadRequestException.class,
                () -> passwordResetService.resetPassword("expired-token", "new-password"));

        verifyNoInteractions(passwordEncoder, utilisateurRepository);
    }

    private Patient activePatient() {
        Patient patient = new Patient();
        patient.setId(42L);
        patient.setEmail("patient@example.com");
        patient.setPrenom("Aminata");
        patient.setActif(true);
        return patient;
    }

    private PasswordResetToken tokenFor(Patient patient, Instant expiresAt) {
        PasswordResetToken token = new PasswordResetToken();
        token.setUtilisateur(patient);
        token.setTokenHash(SecureTokenUtils.hashToken("one-time-reset-token"));
        token.setExpiresAt(expiresAt);
        return token;
    }
}
