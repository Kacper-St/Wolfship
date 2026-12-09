package pl.wolfship.notifications.infrastructure;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    /**
     * Sends an HTML e-mail. Transient delivery failures are retried with backoff; errors in preparing
     * the message are not retried, because repeating them cannot succeed.
     *
     * @param to      recipient address
     * @param subject message subject
     * @param body    message body in HTML
     * @throws org.springframework.mail.MailException if the message cannot be prepared or sent after retries
     */
    @Retryable(
            includes = MailException.class,
            excludes = MailPreparationException.class,
            maxRetries = 2,
            delayString = "${app.mail.retry.delay:2s}",
            multiplier = 2
    )
    public void sendEmail(String to, String subject, String body) {
        MimeMessage message = createMessage(to, subject, body);
        mailSender.send(message);
        log.info("Email sent to: {}", to);
    }

    private MimeMessage createMessage(String to, String subject, String body) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(body, true);
            helper.setFrom("noreply@wolfship.com");

            return message;
        } catch (MessagingException e) {
            throw new MailPreparationException("Failed to prepare email", e);
        }
    }
}