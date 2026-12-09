package pl.wolfship.shipping.domain.model;

import pl.wolfship.shipping.domain.exception.IllegalShipmentStateTransitionException;
import pl.wolfship.shipping.domain.model.valueobject.Address;
import pl.wolfship.shipping.domain.model.valueobject.GeoPoint;
import pl.wolfship.shipping.domain.model.valueobject.Money;
import pl.wolfship.shipping.domain.model.valueobject.TrackingNumber;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import org.hibernate.annotations.EmbeddedColumnNaming;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "shipments", indexes = {
        @Index(name = "idx_tracking", columnList = "trackingNumber"),
        @Index(name = "idx_sender", columnList = "senderId"),
        @Index(name = "idx_status", columnList = "status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Shipment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @NotNull
    @Column(unique = true, nullable = false)
    private TrackingNumber trackingNumber;

    @NotNull
    @Column(nullable = false)
    private UUID senderId;

    private UUID courierId;

    @NotNull
    @Embedded
    @EmbeddedColumnNaming("sender_%s")
    @Setter(AccessLevel.NONE)
    private Address senderAddress;

    @NotNull
    @Embedded
    @EmbeddedColumnNaming("receiver_%s")
    @Setter(AccessLevel.NONE)
    private Address receiverAddress;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    @Setter(AccessLevel.NONE)
    private ShipmentStatus status = ShipmentStatus.CREATED;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ShipmentSize size;

    @NotNull
    @Embedded
    private Money price;

    @Version
    @Setter(AccessLevel.NONE)
    private long version;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(nullable = false)
    private Instant updatedAt;

    private String labelUrl;

    private Instant pickedUpAt;

    private Instant deliveredAt;

    private Instant cancelledAt;

    /**
     * Assigns geocoded coordinates to the sender and receiver addresses.
     *
     * @param senderCoordinates   coordinates of the sender address
     * @param receiverCoordinates coordinates of the receiver address
     */
    public void locate(GeoPoint senderCoordinates, GeoPoint receiverCoordinates) {
        senderAddress = senderAddress.withCoordinates(senderCoordinates);
        receiverAddress = receiverAddress.withCoordinates(receiverCoordinates);
    }

    /**
     * Moves the shipment to the target status and records the time of business milestones:
     * pick-up, delivery and cancellation.
     *
     * @param target the requested next status
     * @param clock  source of the current time
     * @throws IllegalShipmentStateTransitionException if the transition is not allowed from the current status
     */
    public void changeStatus(ShipmentStatus target, Clock clock) {
        if (!status.canTransitionTo(target)) {
            throw new IllegalShipmentStateTransitionException(trackingNumber.value(), status, target);
        }

        status = target;

        switch (target) {
            case PICKED_UP -> pickedUpAt = Instant.now(clock);
            case DELIVERED -> deliveredAt = Instant.now(clock);
            case CANCELLED -> cancelledAt = Instant.now(clock);
            default -> {
            }
        }
    }
}
