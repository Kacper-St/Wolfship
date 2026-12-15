package pl.wolfship.notification.mail;

import lombok.Getter;
import org.springframework.mail.MailException;

@Getter
public class RecipientRejectedException extends MailException {

    private final int smtpCode;

    public RecipientRejectedException(int smtpCode, Throwable cause) {
        super("Mail server rejected the recipient with SMTP code " + smtpCode, cause);
        this.smtpCode = smtpCode;
    }
}
