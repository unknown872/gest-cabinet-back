package gest_cabinet_back.service.impl;

import gest_cabinet_back.dto.UtilisateurRequestDTO;
import gest_cabinet_back.dto.UtilisateurResponseDTO;
import gest_cabinet_back.event.EmailVerificationRequestedEvent;
import gest_cabinet_back.exception.BadRequestException;
import gest_cabinet_back.model.EmailVerificationToken;
import gest_cabinet_back.model.Utilisateur;
import gest_cabinet_back.repository.EmailVerificationTokenRepository;
import gest_cabinet_back.repository.UtilisateurRepository;
import gest_cabinet_back.service.EmailNotificationService;
import gest_cabinet_back.service.EmailVerificationService;
import gest_cabinet_back.service.SecureTokenUtils;
import gest_cabinet_back.service.UtilisateurService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

@Service
public class EmailVerificationServiceImpl implements EmailVerificationService {

    private static final Duration TOKEN_LIFETIME = Duration.ofHours(24);
    private static final String INVALID_TOKEN_MESSAGE =
            "Le lien de confirmation est invalide ou a expiré. Demandez un nouvel e-mail de confirmation.";

    private final UtilisateurService utilisateurService;
    private final UtilisateurRepository utilisateurRepository;
    private final EmailVerificationTokenRepository tokenRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final EmailNotificationService emailNotificationService;
    private final PasswordEncoder passwordEncoder;

    public EmailVerificationServiceImpl(
            UtilisateurService utilisateurService,
            UtilisateurRepository utilisateurRepository,
            EmailVerificationTokenRepository tokenRepository,
            ApplicationEventPublisher eventPublisher,
            EmailNotificationService emailNotificationService,
            PasswordEncoder passwordEncoder) {
        this.utilisateurService = utilisateurService;
        this.utilisateurRepository = utilisateurRepository;
        this.tokenRepository = tokenRepository;
        this.eventPublisher = eventPublisher;
        this.emailNotificationService = emailNotificationService;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public UtilisateurResponseDTO register(UtilisateurRequestDTO dto) {
        emailNotificationService.ensureConfigured();
        UtilisateurResponseDTO response = utilisateurService.creer(dto);
        Utilisateur utilisateur = utilisateurRepository.findById(response.getId())
                .orElseThrow(() -> new IllegalStateException("Created account could not be loaded."));
        utilisateur.setActif(false);
        utilisateurRepository.save(utilisateur);
        response.setActif(false);
        issueVerificationToken(utilisateur,
                dto.getMotDePasse() == null || dto.getMotDePasse().isBlank());
        return response;
    }

    @Override
    @Transactional
    public void resend(String email) {
        emailNotificationService.ensureConfigured();
        utilisateurRepository.findByEmail(email.trim())
                .filter(utilisateur -> !utilisateur.isActif())
                .flatMap(utilisateur -> tokenRepository.findByUtilisateur_Id(utilisateur.getId())
                        .map(token -> utilisateur))
                .ifPresent(utilisateur -> issueVerificationToken(utilisateur, false));
    }

    @Override
    @Transactional
    public void resendActivation(String email) {
        emailNotificationService.ensureConfigured();
        utilisateurRepository.findByEmail(email.trim())
                .filter(utilisateur -> !utilisateur.isActif())
                .flatMap(utilisateur -> tokenRepository.findByUtilisateur_Id(utilisateur.getId())
                        .map(token -> utilisateur))
                .ifPresent(utilisateur -> issueVerificationToken(utilisateur, true));
    }

    @Override
    @Transactional
    public void confirm(String token) {
        confirmToken(token, null);
    }

    @Override
    @Transactional
    public void confirm(String token, String newPassword) {
        if (newPassword == null || newPassword.length() < 8) {
            throw new BadRequestException("Le mot de passe doit contenir au moins 8 caractères.");
        }
        confirmToken(token, newPassword);
    }

    private void confirmToken(String token, String newPassword) {
        EmailVerificationToken verificationToken = tokenRepository
                .findByTokenHashForUpdate(SecureTokenUtils.hashToken(token))
                .filter(storedToken -> storedToken.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new BadRequestException(INVALID_TOKEN_MESSAGE));

        Utilisateur utilisateur = verificationToken.getUtilisateur();
        if (utilisateur.isActif()) {
            throw new BadRequestException(INVALID_TOKEN_MESSAGE);
        }

        if (newPassword != null) {
            utilisateur.setMotDePasse(passwordEncoder.encode(newPassword));
        }
        utilisateur.setActif(true);
        utilisateurRepository.save(utilisateur);
        tokenRepository.delete(verificationToken);
    }

    private void issueVerificationToken(Utilisateur utilisateur, boolean passwordSetupRequired) {
        EmailVerificationToken verificationToken = tokenRepository
                .findByUtilisateur_Id(utilisateur.getId())
                .orElseGet(EmailVerificationToken::new);
        String rawToken = SecureTokenUtils.generateToken();
        verificationToken.setUtilisateur(utilisateur);
        verificationToken.setTokenHash(SecureTokenUtils.hashToken(rawToken));
        verificationToken.setExpiresAt(Instant.now().plus(TOKEN_LIFETIME));
        tokenRepository.save(verificationToken);
        eventPublisher.publishEvent(new EmailVerificationRequestedEvent(
                utilisateur.getId(), utilisateur.getEmail(), utilisateur.getPrenom(), rawToken,
                passwordSetupRequired));
    }
}
