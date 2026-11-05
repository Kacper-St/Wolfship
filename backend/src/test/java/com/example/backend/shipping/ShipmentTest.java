package com.example.backend.shipping;

import com.example.backend.shipping.domain.exception.IllegalShipmentStateTransitionException;
import com.example.backend.shipping.domain.model.Shipment;
import com.example.backend.shipping.domain.model.ShipmentStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static com.example.backend.support.GeocodingStubs.KRAKOW_POINT;
import static com.example.backend.support.GeocodingStubs.WARSAW_POINT;
import static com.example.backend.support.ShipmentBuilder.aShipment;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Shipment")
class ShipmentTest {

    private static final Instant NOW = Instant.parse("2026-09-24T18:00:00Z");

    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    @Test
    @DisplayName("assigns coordinates to sender and receiver addresses")
    void assignsCoordinatesToAddresses() {
        Shipment shipment = aShipment().build();

        shipment.locate(WARSAW_POINT, KRAKOW_POINT);

        assertThat(shipment.getSenderAddress().coordinates()).isEqualTo(WARSAW_POINT);
        assertThat(shipment.getReceiverAddress().coordinates()).isEqualTo(KRAKOW_POINT);
    }

    @Test
    @DisplayName("sets pickedUpAt when picked up")
    void setsPickedUpAtWhenPickedUp() {
        Shipment shipment = aShipment().build();

        shipment.changeStatus(ShipmentStatus.PICKED_UP, clock);

        assertThat(shipment.getStatus()).isEqualTo(ShipmentStatus.PICKED_UP);
        assertThat(shipment.getPickedUpAt()).isEqualTo(NOW);
    }

    @Test
    @DisplayName("sets deliveredAt when delivered")
    void setsDeliveredAtWhenDelivered() {
        Shipment shipment = aShipment().withStatus(ShipmentStatus.OUT_FOR_DELIVERY).build();

        shipment.changeStatus(ShipmentStatus.DELIVERED, clock);

        assertThat(shipment.getStatus()).isEqualTo(ShipmentStatus.DELIVERED);
        assertThat(shipment.getDeliveredAt()).isEqualTo(NOW);
    }

    @Test
    @DisplayName("sets cancelledAt when cancelled")
    void setsCancelledAtWhenCancelled() {
        Shipment shipment = aShipment().build();

        shipment.changeStatus(ShipmentStatus.CANCELLED, clock);

        assertThat(shipment.getStatus()).isEqualTo(ShipmentStatus.CANCELLED);
        assertThat(shipment.getCancelledAt()).isEqualTo(NOW);
    }

    @Test
    @DisplayName("rejects illegal transition and keeps state")
    void rejectsIllegalTransitionAndKeepsState() {
        Shipment shipment = aShipment().withStatus(ShipmentStatus.DELIVERED).build();

        assertThatThrownBy(() -> shipment.changeStatus(ShipmentStatus.CANCELLED, clock))
                .isInstanceOf(IllegalShipmentStateTransitionException.class);

        assertThat(shipment.getStatus()).isEqualTo(ShipmentStatus.DELIVERED);
        assertThat(shipment.getCancelledAt()).isNull();
    }
}
