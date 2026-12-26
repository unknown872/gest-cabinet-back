package gest_cabinet_back.service;

import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmailNotificationServiceTest {

    @Test
    void passwordResetEmailContainsClickableConfiguredLink() throws Exception {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(message);
        EmailNotificationService emailService = new EmailNotificationService(
                mailSender,
                "verified@example.com",
                "smtp-login",
                "smtp-key",
                "https://medicab.example.com/");

        emailService.sendPasswordReset("patient@example.com", "Aminata", "opaque-token");

        verify(mailSender).send(message);
        String content = getMessageContent(message);
        assertTrue(content.contains(
                "https://medicab.example.com/reinitialiser-mot-de-passe?token=opaque-token"));
        assertTrue(content.contains(
                "<a href=\"https://medicab.example.com/reinitialiser-mot-de-passe?token=opaque-token\""));
        assertTrue(content.contains("30 prochaines minutes"));
    }

    private String getMessageContent(MimeMessage message) throws Exception {
        StringBuilder result = new StringBuilder();
        appendContent(message, result);
        return result.toString();
    }

    private void appendContent(Part part, StringBuilder result) throws Exception {
        Object content = part.getContent();
        if (content instanceof Multipart multipart) {
            for (int index = 0; index < multipart.getCount(); index++) {
                appendContent(multipart.getBodyPart(index), result);
            }
        } else {
            result.append(content);
        }
    }
}
