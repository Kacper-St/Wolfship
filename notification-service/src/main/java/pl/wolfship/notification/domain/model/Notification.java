package pl.wolfship.notification.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notifications")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID eventId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Audience audience;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationType type;

    @Column(nullable = false)
    private String recipient;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationStatus status;

    @Column(nullable = false)
    private int attempts;

    private String lastError;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant sentAt;

    private Notification(UUID eventId, Audience audience, NotificationType type, String recipient, Instant createdAt) {
        this.eventId = eventId;
        this.audience = audience;
        this.type = type;
        this.recipient = recipient;
        this.status = NotificationStatus.PENDING;
        this.createdAt = createdAt;
    }

    public static Notification pending(UUID eventId, Audience audience, NotificationType type, String recipient,
                                       Instant now) {
        return new Notification(eventId, audience, type, recipient, now);
    }

    /**
     * Records the start of a delivery attempt. A notification that failed before, for example a record replayed
     * from the dead letter topic, becomes pending again.
     */
    public void startAttempt() {
        status = NotificationStatus.PENDING;
        attempts++;
    }

    /**
     * Marks the notification as accepted by the mail server; this state is final.
     *
     * @param now moment the mail server accepted the message
     */
    public void markSent(Instant now) {
        status = NotificationStatus.SENT;
        sentAt = now;
    }

    /**
     * Records why the last attempt failed. The notification stays pending, because the attempt may be retried.
     *
     * @param error exception class and SMTP reply code, never the server message, which may contain the address
     */
    public void recordFailure(String error) {
        lastError = error;
    }

    /**
     * Marks the notification as failed once its record is on the dead letter topic and no attempt is left.
     */
    public void markFailed() {
        status = NotificationStatus.FAILED;
    }

    public boolean isSent() {
        return status == NotificationStatus.SENT;
    }
}
