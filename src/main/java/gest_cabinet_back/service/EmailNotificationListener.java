package gest_cabinet_back.service;

import gest_cabinet_back.event.PasswordResetRequestedEvent;
import gest_cabinet_back.event.EmailVerificationRequestedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class EmailNotificationListener {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationListener.class);

    private final EmailNotificationService emailNotificationService;

    public EmailNotificationListener(EmailNotificationService emailNotificationService) {
        this.emailNotificationService = emailNotificationService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPasswordResetRequested(PasswordResetRequestedEvent event) {
        try {
            emailNotificationService.sendPasswordReset(
                    event.email(), event.firstName(), event.token());
        } catch (MailException | IllegalArgumentException | IllegalStateException exception) {
            log.error("Failed to send password-reset email for user id {}.", event.userId(), exception);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onEmailVerificationRequested(EmailVerificationRequestedEvent event) {
        try {
            if (event.passwordSetupRequired()) {
                emailNotificationService.sendAccountActivation(
                        event.email(), event.firstName(), event.token());
            } else {
                emailNotificationService.sendEmailVerification(
                        event.email(), event.firstName(), event.token());
            }
        } catch (MailException | IllegalArgumentException | IllegalStateException exception) {
            log.error("Failed to send email-verification message for user id {}.", event.userId(), exception);
        }
    }
}
