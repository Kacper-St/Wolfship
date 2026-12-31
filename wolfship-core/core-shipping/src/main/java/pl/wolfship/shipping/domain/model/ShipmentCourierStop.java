package pl.wolfship.shipping.domain.model;

import pl.wolfship.events.StopAddress;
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
@Table(name = "shipment_courier_stops")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ShipmentCourierStop {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID shipmentId;

    @Column(nullable = false)
    private UUID courierUserId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StopAddress stopAddress;

    @Column(nullable = false)
    private Instant assignedAt;

    public ShipmentCourierStop(UUID shipmentId, UUID courierUserId, StopAddress stopAddress, Instant assignedAt) {
        this.shipmentId = shipmentId;
        this.courierUserId = courierUserId;
        this.stopAddress = stopAddress;
        this.assignedAt = assignedAt;
    }
}
