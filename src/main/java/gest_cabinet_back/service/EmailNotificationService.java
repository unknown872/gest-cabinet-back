package gest_cabinet_back.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import gest_cabinet_back.exception.EmailServiceUnavailableException;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

@Service
public class EmailNotificationService {

    private final JavaMailSender mailSender;
    private final String senderEmail;
    private final String smtpUsername;
    private final String smtpPassword;
    private final String frontendUrl;

    public EmailNotificationService(
            JavaMailSender mailSender,
            @Value("${app.mail.from:}") String senderEmail,
            @Value("${spring.mail.username:}") String smtpUsername,
            @Value("${spring.mail.password:}") String smtpPassword,
            @Value("${app.frontend-url:http://localhost:3000}") String frontendUrl) {
        this.mailSender = mailSender;
        this.senderEmail = senderEmail;
        this.smtpUsername = smtpUsername;
        this.smtpPassword = smtpPassword;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
    }

    public void sendPasswordReset(String email, String firstName, String token) {
        String resetUrl = frontendUrl + "/reinitialiser-mot-de-passe?token=" + token;
        String text = "Bonjour " + firstName + ",\n\n"
                + "Une demande de réinitialisation du mot de passe de votre compte MédiCab a été reçue.\n"
                + "Utilisez ce lien dans les 30 prochaines minutes :\n"
                + resetUrl + "\n\n"
                + "Si vous n'êtes pas à l'origine de cette demande, ignorez cet e-mail.\n\n"
                + "L'équipe MédiCab";
        String html = "<!doctype html><html lang=\"fr\"><body style=\"font-family:Arial,sans-serif;"
                + "color:#18374d;line-height:1.6\"><main style=\"max-width:600px;margin:0 auto\">"
                + "<p>Bonjour " + escapeHtml(firstName) + ",</p>"
                + "<p>Une demande de réinitialisation du mot de passe de votre compte MédiCab a été reçue. "
                + "Utilisez ce lien dans les 30 prochaines minutes.</p>"
                + "<p><a href=\"" + escapeHtml(resetUrl) + "\" style=\"display:inline-block;padding:12px 20px;"
                + "background:#0e8b8c;color:#fff;text-decoration:none;border-radius:8px\">"
                + "Réinitialiser mon mot de passe</a></p>"
                + "<p>Si le bouton ne fonctionne pas, utilisez ce lien : <a href=\""
                + escapeHtml(resetUrl) + "\">" + escapeHtml(resetUrl) + "</a></p>"
                + "<p>Si vous n'êtes pas à l'origine de cette demande, ignorez cet e-mail.</p>"
                + "<p>L'équipe MédiCab</p></main></body></html>";
        send(email, "Réinitialisation de votre mot de passe MédiCab", text, html);
    }

    public void sendEmailVerification(String email, String firstName, String token) {
        String confirmationUrl = frontendUrl + "/verifier-email?token=" + token;
        String text = "Bonjour " + firstName + ",\n\n"
                + "Confirmez votre adresse e-mail dans les 24 prochaines heures pour activer votre compte MédiCab :\n"
                + confirmationUrl + "\n\n"
                + "Si vous n'êtes pas à l'origine de cette inscription, ignorez cet e-mail.\n\n"
                + "L'équipe MédiCab";
        String html = "<!doctype html><html lang=\"fr\"><body style=\"font-family:Arial,sans-serif;"
                + "color:#18374d;line-height:1.6\"><main style=\"max-width:600px;margin:0 auto\">"
                + "<p>Bonjour " + escapeHtml(firstName) + ",</p>"
                + "<p>Confirmez votre adresse e-mail dans les 24 prochaines heures pour activer votre compte MédiCab.</p>"
                + "<p><a href=\"" + escapeHtml(confirmationUrl) + "\" style=\"display:inline-block;padding:12px 20px;"
                + "background:#0e8b8c;color:#fff;text-decoration:none;border-radius:8px\">"
                + "Confirmer mon adresse e-mail</a></p>"
                + "<p>Si le bouton ne fonctionne pas, utilisez ce lien : <a href=\""
                + escapeHtml(confirmationUrl) + "\">" + escapeHtml(confirmationUrl) + "</a></p>"
                + "<p>Si vous n'êtes pas à l'origine de cette inscription, ignorez cet e-mail.</p>"
                + "<p>L'équipe MédiCab</p></main></body></html>";
        send(email, "Confirmez votre adresse e-mail MédiCab", text, html);
    }

    public void sendAccountActivation(String email, String firstName, String token) {
        String activationUrl = frontendUrl + "/activer-compte?token=" + token;
        String text = "Bonjour " + firstName + ",\n\n"
                + "Choisissez votre mot de passe dans les 24 prochaines heures pour activer votre compte M\u00e9diCab :\n"
                + activationUrl + "\n\n"
                + "Si vous n'\u00eates pas \u00e0 l'origine de cette cr\u00e9ation, ignorez cet e-mail.\n\n"
                + "L'\u00e9quipe M\u00e9diCab";
        String safeUrl = escapeHtml(activationUrl);
        String html = "<!doctype html><html lang=\"fr\"><body style=\"font-family:Arial,sans-serif;"
                + "color:#18374d;line-height:1.6\"><main style=\"max-width:600px;margin:0 auto\">"
                + "<p>Bonjour " + escapeHtml(firstName) + ",</p>"
                + "<p>Choisissez votre mot de passe dans les 24 prochaines heures pour activer votre compte M\u00e9diCab.</p>"
                + "<p><a href=\"" + safeUrl + "\" style=\"display:inline-block;padding:12px 20px;"
                + "background:#0e8b8c;color:#fff;text-decoration:none;border-radius:8px\">Activer mon compte</a></p>"
                + "<p>Si le bouton ne fonctionne pas, utilisez ce lien : <a href=\"" + safeUrl + "\">"
                + safeUrl + "</a></p>"
                + "<p>Si vous n'\u00eates pas \u00e0 l'origine de cette cr\u00e9ation, ignorez cet e-mail.</p>"
                + "<p>L'\u00e9quipe M\u00e9diCab</p></main></body></html>";
        send(email, "Activez votre compte M\u00e9diCab", text, html);
    }

    public void ensureConfigured() {
        if (senderEmail.isBlank() || smtpUsername.isBlank() || smtpPassword.isBlank()) {
            throw new EmailServiceUnavailableException();
        }
    }

    private void send(String recipient, String subject, String text, String html) {
        ensureConfigured();

        MimeMessage message = mailSender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(
                    message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(senderEmail);
            helper.setTo(recipient);
            helper.setSubject(subject);
            helper.setText(text, html);
        } catch (MessagingException exception) {
            throw new MailPreparationException("Could not prepare MédiCab email.", exception);
        }
        mailSender.send(message);
    }

    private String escapeHtml(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
