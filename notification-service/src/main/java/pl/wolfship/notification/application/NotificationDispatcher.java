package pl.wolfship.notification.application;

import pl.wolfship.notification.mail.EmailService;
import pl.wolfship.notification.mail.MailContent;
import pl.wolfship.notification.mail.MailTemplateRenderer;
import pl.wolfship.notification.mail.RecipientRejectedException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationDispatcher {

    private final NotificationAttemptService attemptService;
    private final MailTemplateRenderer mailTemplateRenderer;
    private final EmailService emailService;

    /**
     * Delivers a notification at least once. A notification that was already sent is skipped. The mail is sent
     * outside of any transaction; a crash between sending and recording the result sends it again.
     *
     * @param command notification to deliver
     * @throws MailException if sending fails; the Kafka error handler decides on retries
     */
    public void dispatch(NotificationCommand command) {
        Optional<UUID> notificationId = attemptService.startAttempt(command);
        if (notificationId.isEmpty()) {
            log.debug("Skipping already sent notification for event {}", command.eventId());
            return;
        }
        send(notificationId.get(), command);
    }

    private void send(UUID notificationId, NotificationCommand command) {
        MailContent content = mailTemplateRenderer.render(command.type(), command.model());
        try {
            emailService.sendEmail(command.recipient(), content);
        } catch (MailException e) {
            String error = failureSummary(e);
            attemptService.recordFailure(notificationId, error);
            log.warn("Notification {} for event {} failed: {}", notificationId, command.eventId(), error);
            throw e;
        }
        attemptService.markSent(notificationId);
        log.info("Notification {} for event {} sent", notificationId, command.eventId());
    }

    private String failureSummary(MailException failure) {
        String exceptionName = failure.getClass().getSimpleName();
        if (failure instanceof RecipientRejectedException rejected) {
            return exceptionName + " SMTP " + rejected.getSmtpCode();
        }
        return exceptionName;
    }
}
