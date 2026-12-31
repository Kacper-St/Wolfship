package pl.wolfship.operations.domain.model;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.UUID;

@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "couriers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Courier {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CourierType courierType;

    @Column
    private UUID zoneId;

    @Column
    private UUID sourceHubId;

    @Column
    private UUID targetHubId;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(nullable = false)
    private Instant updatedAt;

    /**
     * Tells whether the courier may perform the task: an active courier serving the hub connection
     * of a line-haul task, or the zone of any other task.
     *
     * @param task the task to perform
     * @return {@code true} if the task can be assigned to this courier
     */
    public boolean canPerform(Task task) {
        return active && switch (task.getTaskType()) {
            case LINE_HAUL -> sourceHubId != null && sourceHubId.equals(task.getSourceHubId())
                    && targetHubId != null && targetHubId.equals(task.getTargetHubId());
            case PICKUP, HUB_DROPOFF, HUB_PICKUP, DELIVERY -> zoneId != null && zoneId.equals(task.getZoneId());
        };
    }
}