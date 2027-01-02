package pl.wolfship.shipping;

import pl.wolfship.events.RouteDirection;
import pl.wolfship.events.ShipmentScannedEvent;
import pl.wolfship.events.TaskCompletionStatus;
import pl.wolfship.shipping.application.listener.ShipmentStatusUpdateListener;
import pl.wolfship.shipping.domain.model.Shipment;
import pl.wolfship.shipping.domain.model.ShipmentStatus;
import pl.wolfship.shipping.domain.repository.ShipmentRepository;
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

import static pl.wolfship.support.ShipmentBuilder.aShipment;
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

    private ShipmentScannedEvent scanned(Shipment shipment, TaskCompletionStatus completionStatus, int taskSequence) {
        return new ShipmentScannedEvent(UUID.randomUUID(), clock.instant(), shipment.getId(),
                shipment.getTrackingNumber().value(), RouteDirection.OUTBOUND, completionStatus, taskSequence,
                UUID.randomUUID(), null, "Strefa nadawcy", "receiver@test.com", false);
    }

    @Test
    @DisplayName("applies allowed transition and saves shipment")
    void appliesAllowedTransition() {
        Shipment shipment = aShipment().build();
        when(shipmentRepository.findByTrackingNumber(shipment.getTrackingNumber())).thenReturn(Optional.of(shipment));

        listener.onShipmentScanned(scanned(shipment, TaskCompletionStatus.PICKED_UP, 1));

        assertThat(shipment.getStatus()).isEqualTo(ShipmentStatus.PICKED_UP);
        verify(shipmentRepository).save(shipment);
    }

    @Test
    @DisplayName("ignores already applied scan without saving")
    void ignoresAlreadyAppliedScan() {
        Shipment shipment = aShipment().withStatus(ShipmentStatus.PICKED_UP).withLastTaskSequence(1).build();
        when(shipmentRepository.findByTrackingNumber(shipment.getTrackingNumber())).thenReturn(Optional.of(shipment));

        listener.onShipmentScanned(scanned(shipment, TaskCompletionStatus.PICKED_UP, 1));

        assertThat(shipment.getStatus()).isEqualTo(ShipmentStatus.PICKED_UP);
        verify(shipmentRepository, never()).save(any());
    }
}
