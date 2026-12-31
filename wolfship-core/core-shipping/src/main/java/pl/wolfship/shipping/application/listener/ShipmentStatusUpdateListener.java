package pl.wolfship.shipping.application.listener;

import pl.wolfship.events.RouteDirection;
import pl.wolfship.events.ShipmentScannedEvent;
import pl.wolfship.events.TaskCompletionStatus;
import pl.wolfship.shipping.domain.exception.ShipmentNotFoundException;
import pl.wolfship.shipping.domain.model.Shipment;
import pl.wolfship.shipping.domain.model.ShipmentStatus;
import pl.wolfship.shipping.domain.model.valueobject.TrackingNumber;
import pl.wolfship.shipping.domain.repository.ShipmentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import java.time.Clock;

@Slf4j
@Component
@RequiredArgsConstructor
public class ShipmentStatusUpdateListener {

    private final ShipmentRepository shipmentRepository;
    private final Clock clock;

    /**
     * Advances the shipment status after a courier scan, in a new transaction. Concurrent updates of the same
     * shipment are resolved by optimistic locking and retried. Scans are applied in task order: a repeated
     * or older scan, or a late scan of a shipment in a terminal status, is ignored, and a scan that arrives
     * before an earlier one fails, so the publication is resubmitted once the earlier scan has been applied.
     * Scans on the way back to the sender keep the status until the shipment is handed over.
     *
     * @param event scan reported by the operations module
     * @throws ShipmentNotFoundException if the shipment does not exist
     * @throws pl.wolfship.shipping.domain.exception.ScanOutOfOrderException if an earlier scan is still missing
     */
    @ApplicationModuleListener
    @Retryable(
            includes = ObjectOptimisticLockingFailureException.class,
            maxRetries = 2,
            delay = 100,
            multiplier = 2
    )
    public void onShipmentScanned(ShipmentScannedEvent event) {
        log.info("Applying scan of shipment: {} → {}", event.trackingNumber(), event.completionStatus());

        Shipment shipment = shipmentRepository
                .findByTrackingNumber(new TrackingNumber(event.trackingNumber()))
                .orElseThrow(() -> new ShipmentNotFoundException("Shipment not found: " + event.trackingNumber()));

        if (!shipment.applyScan(event.taskSequence(), resolveTargetStatus(event), clock)) {
            log.debug("Ignoring scan of task {} for shipment {} in status {}, last applied task {}",
                    event.taskSequence(), event.trackingNumber(), shipment.getStatus(), shipment.getLastTaskSequence());
            return;
        }

        shipmentRepository.save(shipment);
        log.info("Shipment {} status after scan: {}", event.trackingNumber(), shipment.getStatus());
    }

    private ShipmentStatus resolveTargetStatus(ShipmentScannedEvent event) {
        boolean intermediateReturnScan = event.direction() == RouteDirection.RETURN
                && event.completionStatus() != TaskCompletionStatus.RETURNED_TO_SENDER;
        return intermediateReturnScan ? null : mapToShipmentStatus(event.completionStatus());
    }

    private ShipmentStatus mapToShipmentStatus(TaskCompletionStatus status) {
        return switch (status) {
            case PICKED_UP -> ShipmentStatus.PICKED_UP;
            case IN_HUB -> ShipmentStatus.IN_HUB;
            case IN_TRANSIT -> ShipmentStatus.IN_TRANSIT;
            case OUT_FOR_DELIVERY -> ShipmentStatus.OUT_FOR_DELIVERY;
            case DELIVERED -> ShipmentStatus.DELIVERED;
            case RETURNED_TO_SENDER -> ShipmentStatus.RETURNED_TO_SENDER;
        };
    }
}