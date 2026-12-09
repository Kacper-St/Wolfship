package pl.wolfship.shipping.application.listener;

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
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Clock;

@Slf4j
@Component
@RequiredArgsConstructor
public class ShipmentStatusUpdateListener {

    private final ShipmentRepository shipmentRepository;
    private final Clock clock;

    /**
     * Advances the shipment status after a courier scan, in a new transaction. Concurrent updates of the same
     * shipment are resolved by optimistic locking and retried. Transitions that are not allowed, for example
     * a late scan of a cancelled shipment, are logged and ignored instead of failing.
     *
     * @param event scan reported by the operations module
     * @throws ShipmentNotFoundException if the shipment does not exist
     */
    @Async
    @Retryable(
            includes = ObjectOptimisticLockingFailureException.class,
            maxRetries = 2,
            delay = 100,
            multiplier = 2
    )
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onShipmentScanned(ShipmentScannedEvent event) {
        log.info("Updating shipment status: {} → {}", event.trackingNumber(), event.completionStatus());

        Shipment shipment = shipmentRepository
                .findByTrackingNumber(new TrackingNumber(event.trackingNumber()))
                .orElseThrow(() -> new ShipmentNotFoundException("Shipment not found: " + event.trackingNumber()));

        ShipmentStatus newStatus = mapToShipmentStatus(event.completionStatus());
        if (!shipment.getStatus().canTransitionTo(newStatus)) {
            log.warn("Ignoring illegal status transition for shipment {}: {} -> {}",
                    event.trackingNumber(), shipment.getStatus(), newStatus);
            return;
        }

        shipment.changeStatus(newStatus, clock);

        shipmentRepository.save(shipment);
        log.info("Shipment {} status updated to: {}", event.trackingNumber(), newStatus);
    }

    private ShipmentStatus mapToShipmentStatus(TaskCompletionStatus status) {
        return switch (status) {
            case PICKED_UP -> ShipmentStatus.PICKED_UP;
            case IN_HUB -> ShipmentStatus.IN_HUB;
            case IN_TRANSIT -> ShipmentStatus.IN_TRANSIT;
            case OUT_FOR_DELIVERY -> ShipmentStatus.OUT_FOR_DELIVERY;
            case DELIVERED -> ShipmentStatus.DELIVERED;
            case CANCELLED -> ShipmentStatus.CANCELLED;
        };
    }
}