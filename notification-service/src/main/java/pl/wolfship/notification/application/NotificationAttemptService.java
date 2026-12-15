package pl.wolfship.notification.application;

import pl.wolfship.notification.domain.exception.NotificationNotFoundException;
import pl.wolfship.notification.domain.model.Notification;
import pl.wolfship.notification.domain.model.NotificationStatus;
import pl.wolfship.notification.domain.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Keeps the delivery state of notifications. Each method is a short transaction of its own, so no database
 * connection waits for the mail server.
 */
@Service
@RequiredArgsConstructor
public class NotificationAttemptService {

    private final NotificationRepository notificationRepository;
    private final Clock clock;

    /**
     * Starts a delivery attempt: creates the notification on the first one and counts every attempt.
     *
     * @param command notification to deliver
     * @return identifier of the notification to send, or empty when it was already sent
     */
    @Transactional
    public Optional<UUID> startAttempt(NotificationCommand command) {
        Notification notification = notificationRepository
                .findByEventIdAndAudience(command.eventId(), command.audience())
                .orElseGet(() -> createPending(command));
        if (notification.isSent()) {
            return Optional.empty();
        }
        notification.startAttempt();
        return Optional.of(notification.getId());
    }

    private Notification createPending(NotificationCommand command) {
        Notification notification = Notification.pending(command.eventId(), command.audience(), command.type(),
                command.recipient(), Instant.now(clock));
        return notificationRepository.save(notification);
    }

    /**
     * Marks the notification as accepted by the mail server.
     *
     * @param notificationId identifier returned by {@link #startAttempt(NotificationCommand)}
     */
    @Transactional
    public void markSent(UUID notificationId) {
        findNotification(notificationId).markSent(Instant.now(clock));
    }

    /**
     * Records why the last attempt failed; the notification stays pending until retries run out.
     *
     * @param notificationId identifier returned by {@link #startAttempt(NotificationCommand)}
     * @param error          description without personal data
     */
    @Transactional
    public void recordFailure(UUID notificationId, String error) {
        findNotification(notificationId).recordFailure(error);
    }

    /**
     * Marks every pending notification of the event as failed. Called after the record reached the dead letter
     * topic; notifications of the event that were already sent stay sent.
     *
     * @param eventId identifier of the event whose record is on the dead letter topic
     */
    @Transactional
    public void markFailed(UUID eventId) {
        notificationRepository.findByEventIdAndStatus(eventId, NotificationStatus.PENDING)
                .forEach(Notification::markFailed);
    }

    private Notification findNotification(UUID notificationId) {
        return notificationRepository.findById(notificationId)
                .orElseThrow(() -> new NotificationNotFoundException(notificationId));
    }
}
