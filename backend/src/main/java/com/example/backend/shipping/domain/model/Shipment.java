package com.example.backend.shipping.domain.model;

import com.example.backend.shipping.domain.exception.IllegalShipmentStateTransitionException;
import com.example.backend.shipping.domain.model.valueobject.Money;
import com.example.backend.shipping.domain.model.valueobject.TrackingNumber;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.*;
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
    @OneToOne(fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "sender_address_id")
    private Address senderAddress;

    @NotNull
    @OneToOne(fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "receiver_address_id")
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
