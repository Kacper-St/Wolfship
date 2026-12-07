package com.example.backend.notifications;

import com.example.backend.notifications.infrastructure.EmailService;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.retry.annotation.EnableRetry;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringJUnitConfig(EmailServiceRetryTest.RetryTestConfiguration.class)
@TestPropertySource(properties = "app.mail.retry.delay-ms=1")
@DisplayName("EmailService retry")
class EmailServiceRetryTest {

    private static final String RECIPIENT = "receiver@test.com";
    private static final int MAX_ATTEMPTS = 3;

    @Configuration
    @EnableRetry
    @Import(EmailService.class)
    static class RetryTestConfiguration {
    }

    @MockitoBean
    private JavaMailSender mailSender;

    @Autowired
    private EmailService emailService;

    @BeforeEach
    void setUp() {
        when(mailSender.createMimeMessage()).thenAnswer(invocation -> new MimeMessage((Session) null));
    }

    private void sendEmail() {
        emailService.sendEmail(RECIPIENT, "Subject", "<p>Body</p>");
    }

    @Test
    @DisplayName("sends mail once when delivery succeeds")
    void sendsOnceWhenDeliverySucceeds() {
        sendEmail();

        verify(mailSender).send(any(MimeMessage.class));
    }

    @Test
    @DisplayName("retries failed delivery three times and recovers")
    void retriesFailedDeliveryAndRecovers() {
        doThrow(new MailSendException("SMTP unavailable")).when(mailSender).send(any(MimeMessage.class));

        assertThatCode(this::sendEmail).doesNotThrowAnyException();

        verify(mailSender, times(MAX_ATTEMPTS)).send(any(MimeMessage.class));
    }

    @Test
    @DisplayName("does not retry when mail cannot be prepared")
    void doesNotRetryPreparationFailure() {
        when(mailSender.createMimeMessage()).thenThrow(new MailPreparationException("Invalid message"));

        assertThatCode(this::sendEmail).doesNotThrowAnyException();

        verify(mailSender).createMimeMessage();
        verify(mailSender, never()).send(any(MimeMessage.class));
    }
}
