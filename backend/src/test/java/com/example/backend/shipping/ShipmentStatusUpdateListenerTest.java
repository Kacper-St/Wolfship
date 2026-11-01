package com.example.backend.shipping;

import com.example.backend.operations.application.event.ShipmentScannedEvent;
import com.example.backend.operations.domain.model.TaskCompletionStatus;
import com.example.backend.shipping.application.listener.ShipmentStatusUpdateListener;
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
import java.util.UUID;

import static com.example.backend.support.ShipmentBuilder.aShipment;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ShipmentStatusUpdateListener")
class ShipmentStatusUpdateListenerTest {

    @Mock
    private ShipmentRepository shipmentRepository;

    private final Clock clock = Clock.fixed(Instant.parse("2026-09-24T18:00:00Z"), ZoneOffset.UTC);

    private ShipmentStatusUpdateListener listener;

    @BeforeEach
    void setUp() {
        listener = new ShipmentStatusUpdateListener(shipmentRepository, clock);
    }

    private ShipmentScannedEvent scanned(Shipment shipment, TaskCompletionStatus completionStatus) {
        return new ShipmentScannedEvent(shipment.getId(), shipment.getTrackingNumber().value(), completionStatus,
                UUID.randomUUID(), "Strefa nadawcy", "Paczka odebrana przez kuriera", "receiver@test.com");
    }

    @Test
    @DisplayName("applies allowed transition and saves shipment")
    void appliesAllowedTransition() {
        Shipment shipment = aShipment().build();
        when(shipmentRepository.findByTrackingNumber(shipment.getTrackingNumber())).thenReturn(Optional.of(shipment));

        listener.onShipmentScanned(scanned(shipment, TaskCompletionStatus.PICKED_UP));

        assertThat(shipment.getStatus()).isEqualTo(ShipmentStatus.PICKED_UP);
        verify(shipmentRepository).save(shipment);
    }

    @Test
    @DisplayName("ignores illegal transition without saving")
    void ignoresIllegalTransition() {
        Shipment shipment = aShipment().build();
        when(shipmentRepository.findByTrackingNumber(shipment.getTrackingNumber())).thenReturn(Optional.of(shipment));

        listener.onShipmentScanned(scanned(shipment, TaskCompletionStatus.DELIVERED));

        assertThat(shipment.getStatus()).isEqualTo(ShipmentStatus.CREATED);
        verify(shipmentRepository, never()).save(any());
    }
}
