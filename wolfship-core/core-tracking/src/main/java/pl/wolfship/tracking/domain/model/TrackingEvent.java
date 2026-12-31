package pl.wolfship.tracking.domain.model;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.UUID;

@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "tracking_events")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrackingEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID shipmentId;

    @Column(nullable = false)
    private String trackingNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TrackingStatus status;

    @Column(length = 500)
    private String description;

    @Column(length = 255)
    private String location;

    private UUID hubId;

    @Column(name = "event_id", unique = true)
    private UUID sourceEventId;

    @Column(nullable = false)
    private Instant occurredAt;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}