package pl.wolfship.notifications.infrastructure;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    /**
     * Sends an HTML e-mail in a single attempt. Retries belong to the caller, so failures are not multiplied.
     *
     * @param to      recipient address
     * @param subject message subject
     * @param body    message body in HTML
     * @throws MailPreparationException if the message cannot be prepared; repeating it cannot succeed
     * @throws org.springframework.mail.MailException if the message cannot be sent
     */
    public void sendEmail(String to, String subject, String body) {
        MimeMessage message = createMessage(to, subject, body);
        mailSender.send(message);
        log.info("Email sent");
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