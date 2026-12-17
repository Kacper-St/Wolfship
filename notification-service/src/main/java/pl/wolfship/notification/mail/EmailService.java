package pl.wolfship.notification.mail;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import org.eclipse.angus.mail.smtp.SMTPAddressFailedException;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class EmailService {

    private static final int SMTP_PERMANENT_FAILURE = 500;
    private static final String LIGHT_LOGO_ID = "logo-light";
    private static final String DARK_LOGO_ID = "logo-dark";
    private static final ClassPathResource LIGHT_LOGO = new ClassPathResource("mail/logo-light.png");
    private static final ClassPathResource DARK_LOGO = new ClassPathResource("mail/logo-dark.png");

    private final JavaMailSender mailSender;

    /**
     * Sends an HTML e-mail in a single attempt. Retries belong to the caller, so failures are not multiplied.
     *
     * @param to      recipient address
     * @param content subject and HTML body
     * @throws MailPreparationException if the message cannot be prepared; repeating it cannot succeed
     * @throws RecipientRejectedException if the server rejected the recipient permanently (SMTP 5xx)
     * @throws MailSendException if the message cannot be sent for now, for example the server is unavailable
     */
    public void sendEmail(String to, MailContent content) {
        MimeMessage message = createMessage(to, content);
        try {
            mailSender.send(message);
        } catch (MailSendException e) {
            Optional<SMTPAddressFailedException> rejection = findPermanentRejection(e);
            if (rejection.isPresent()) {
                throw new RecipientRejectedException(rejection.get().getReturnCode(), e);
            }
            throw e;
        }
    }

    private Optional<SMTPAddressFailedException> findPermanentRejection(MailSendException failure) {
        return Arrays.stream(failure.getMessageExceptions())
                .map(Throwable::getCause)
                .filter(SMTPAddressFailedException.class::isInstance)
                .map(SMTPAddressFailedException.class::cast)
                .filter(rejection -> rejection.getReturnCode() >= SMTP_PERMANENT_FAILURE)
                .findFirst();
    }

    private MimeMessage createMessage(String to, MailContent content) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setTo(to);
            helper.setSubject(content.subject());
            helper.setText(content.htmlBody(), true);
            helper.addInline(LIGHT_LOGO_ID, LIGHT_LOGO);
            helper.addInline(DARK_LOGO_ID, DARK_LOGO);
            helper.setFrom("noreply@wolfship.com");

            return message;
        } catch (MessagingException e) {
            throw new MailPreparationException("Failed to prepare email", e);
        }
    }
}