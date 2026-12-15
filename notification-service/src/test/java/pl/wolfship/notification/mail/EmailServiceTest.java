package pl.wolfship.notification.mail;

import jakarta.mail.SendFailedException;
import jakarta.mail.Session;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.eclipse.angus.mail.smtp.SMTPAddressFailedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("EmailService")
class EmailServiceTest {

    private static final String RECIPIENT = "receiver@test.com";
    private static final MailContent CONTENT = new MailContent("Subject", "<p>Body</p>");

    @Mock
    private JavaMailSender mailSender;

    private EmailService emailService;

    @BeforeEach
    void setUp() {
        emailService = new EmailService(mailSender);
        when(mailSender.createMimeMessage()).thenAnswer(invocation -> new MimeMessage((Session) null));
    }

    @ParameterizedTest(name = "SMTP {0} -> {1}")
    @CsvSource({
            "550, RecipientRejectedException",
            "450, MailSendException"
    })
    @DisplayName("treats only a permanent recipient rejection as rejected recipient")
    void classifiesRejectedRecipient(int smtpCode, String expectedException) throws AddressException {
        doThrow(rejectedRecipient(smtpCode)).when(mailSender).send(any(MimeMessage.class));

        MailException thrown = catchThrowableOfType(MailException.class,
                () -> emailService.sendEmail(RECIPIENT, CONTENT));

        assertThat(thrown.getClass().getSimpleName()).isEqualTo(expectedException);
    }

    private static MailSendException rejectedRecipient(int smtpCode) throws AddressException {
        SMTPAddressFailedException addressFailure = new SMTPAddressFailedException(new InternetAddress(RECIPIENT),
                "RCPT TO", smtpCode, smtpCode + " 5.1.1 <" + RECIPIENT + ">: Recipient address rejected");
        SendFailedException sendFailure = new SendFailedException("Invalid Addresses", addressFailure);
        return new MailSendException(Map.of(new Object(), sendFailure));
    }
}
