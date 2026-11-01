package com.example.backend.shipping;

import com.example.backend.routing.application.event.RouteCalculationFailedEvent;
import com.example.backend.shipping.application.listener.RouteCalculationFailedListener;
import com.example.backend.shipping.domain.model.Shipment;
import com.example.backend.shipping.domain.model.ShipmentStatus;
import com.example.backend.shipping.domain.repository.ShipmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static com.example.backend.support.ShipmentBuilder.aShipment;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("RouteCalculationFailedListener")
class RouteCalculationFailedListenerTest {

    @Mock
    private ShipmentRepository shipmentRepository;

    private final Clock clock = Clock.fixed(Instant.parse("2026-09-24T18:00:00Z"), ZoneOffset.UTC);

    private RouteCalculationFailedListener listener;

    @BeforeEach
    void setUp() {
        listener = new RouteCalculationFailedListener(shipmentRepository, clock);
    }

    private RouteCalculationFailedEvent routingFailed(Shipment shipment) {
        return new RouteCalculationFailedEvent(shipment.getId(), shipment.getTrackingNumber().value());
    }

    @Test
    @DisplayName("marks created shipment as ROUTING_FAILED")
    void marksCreatedShipmentAsRoutingFailed() {
        Shipment shipment = aShipment().build();
        when(shipmentRepository.findByTrackingNumber(shipment.getTrackingNumber())).thenReturn(Optional.of(shipment));

        listener.onRouteCalculationFailed(routingFailed(shipment));

        assertThat(shipment.getStatus()).isEqualTo(ShipmentStatus.ROUTING_FAILED);
        verify(shipmentRepository).save(shipment);
    }

    @Test
    @DisplayName("ignores routing failure for shipment already picked up")
    void ignoresRoutingFailureForPickedUpShipment() {
        Shipment shipment = aShipment().withStatus(ShipmentStatus.PICKED_UP).build();
        when(shipmentRepository.findByTrackingNumber(shipment.getTrackingNumber())).thenReturn(Optional.of(shipment));

        listener.onRouteCalculationFailed(routingFailed(shipment));

        assertThat(shipment.getStatus()).isEqualTo(ShipmentStatus.PICKED_UP);
        verify(shipmentRepository, never()).save(any());
    }
}
