package pl.wolfship.operations.domain.model;

import jakarta.persistence.*;
import lombok.*;
import pl.wolfship.events.RouteDirection;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "tasks")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID shipmentId;

    @Column(nullable = false)
    private String trackingNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "courier_id")
    private Courier courier;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TaskType taskType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private TaskStatus taskStatus = TaskStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private RouteDirection direction = RouteDirection.OUTBOUND;

    @Column
    private LocalDate scheduledFor;

    @Column
    private String recipientEmail;

    @Column
    private UUID zoneId;

    @Column
    private UUID sourceHubId;

    @Column
    private UUID targetHubId;

    @Column(nullable = false)
    private Integer sequenceOrder;

    @Column
    private UUID manuallyConfirmedBy;

    @Column(length = 500)
    private String manualConfirmationReason;

    @Version
    private long version;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(nullable = false)
    private Instant updatedAt;

    /**
     * Closes the task after the courier has scanned the shipment.
     *
     * @throws IllegalStateException if the task is already closed
     */
    public void complete() {
        close(TaskStatus.COMPLETED);
    }

    /**
     * Closes a delivery confirmed by an administrator instead of a scan, and keeps who confirmed it and why.
     *
     * @param adminId identifier of the administrator
     * @param reason  explanation given by the administrator
     * @throws IllegalStateException if the task is already closed
     */
    public void confirmManually(UUID adminId, String reason) {
        close(TaskStatus.COMPLETED);
        manuallyConfirmedBy = adminId;
        manualConfirmationReason = reason;
    }

    /**
     * Closes the task after an unsuccessful delivery.
     *
     * @throws IllegalStateException if the task is already closed
     */
    public void fail() {
        close(TaskStatus.FAILED);
    }

    /**
     * Closes the task of a cancelled shipment.
     *
     * @throws IllegalStateException if the task is already closed
     */
    public void cancel() {
        close(TaskStatus.CANCELLED);
    }

    /**
     * Hands the task over to a courier, replacing the previous one if there was any.
     *
     * @param newCourier courier who will perform the task
     * @throws IllegalStateException if the task is already closed
     */
    public void assignCourier(Courier newCourier) {
        requirePending();
        courier = newCourier;
    }

    public boolean isAssignedTo(Courier candidate) {
        return courier != null && courier.getId().equals(candidate.getId());
    }

    public boolean isScheduledAfter(LocalDate date) {
        return scheduledFor != null && scheduledFor.isAfter(date);
    }

    private void close(TaskStatus closedStatus) {
        requirePending();
        taskStatus = closedStatus;
    }

    private void requirePending() {
        if (taskStatus != TaskStatus.PENDING) {
            throw new IllegalStateException("Task " + id + " is already " + taskStatus);
        }
    }
}