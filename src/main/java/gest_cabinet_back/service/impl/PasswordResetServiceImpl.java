package gest_cabinet_back.service.impl;

import gest_cabinet_back.event.PasswordResetRequestedEvent;
import gest_cabinet_back.exception.BadRequestException;
import gest_cabinet_back.model.PasswordResetToken;
import gest_cabinet_back.model.Utilisateur;
import gest_cabinet_back.repository.PasswordResetTokenRepository;
import gest_cabinet_back.repository.UtilisateurRepository;
import gest_cabinet_back.service.EmailNotificationService;
import gest_cabinet_back.service.PasswordResetService;
import gest_cabinet_back.service.SecureTokenUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

@Service
public class PasswordResetServiceImpl implements PasswordResetService {

    private static final Duration TOKEN_LIFETIME = Duration.ofMinutes(30);

    private final UtilisateurRepository utilisateurRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher eventPublisher;
    private final EmailNotificationService emailNotificationService;

    public PasswordResetServiceImpl(
            UtilisateurRepository utilisateurRepository,
            PasswordResetTokenRepository tokenRepository,
            PasswordEncoder passwordEncoder,
            ApplicationEventPublisher eventPublisher,
            EmailNotificationService emailNotificationService) {
        this.utilisateurRepository = utilisateurRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.eventPublisher = eventPublisher;
        this.emailNotificationService = emailNotificationService;
    }

    @Override
    @Transactional
    public void requestPasswordReset(String email) {
        emailNotificationService.ensureConfigured();
        utilisateurRepository.findByEmail(email.trim())
                .filter(Utilisateur::isActif)
                .ifPresent(this::issueResetToken);
    }

    @Override
    @Transactional
    public void resetPassword(String token, String newPassword) {
        PasswordResetToken resetToken = tokenRepository
                .findByTokenHashForUpdate(SecureTokenUtils.hashToken(token))
                .filter(storedToken -> storedToken.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new BadRequestException(
                        "Le lien de réinitialisation est invalide ou a expiré. Demandez un nouveau lien."));

        Utilisateur utilisateur = resetToken.getUtilisateur();
        if (!utilisateur.isActif()) {
            throw new BadRequestException(
                    "Le lien de réinitialisation est invalide ou a expiré. Demandez un nouveau lien.");
        }
        utilisateur.setMotDePasse(passwordEncoder.encode(newPassword));
        utilisateurRepository.save(utilisateur);
        tokenRepository.delete(resetToken);
    }

    private void issueResetToken(Utilisateur utilisateur) {
        PasswordResetToken resetToken = tokenRepository.findByUtilisateur_Id(utilisateur.getId())
                .orElseGet(PasswordResetToken::new);
        String rawToken = SecureTokenUtils.generateToken();
        resetToken.setUtilisateur(utilisateur);
        resetToken.setTokenHash(SecureTokenUtils.hashToken(rawToken));
        resetToken.setExpiresAt(Instant.now().plus(TOKEN_LIFETIME));
        tokenRepository.save(resetToken);
        eventPublisher.publishEvent(new PasswordResetRequestedEvent(
                utilisateur.getId(), utilisateur.getEmail(), utilisateur.getPrenom(), rawToken));
    }
}
