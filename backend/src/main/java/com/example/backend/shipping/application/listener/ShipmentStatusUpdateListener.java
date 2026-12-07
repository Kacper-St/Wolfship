package com.example.backend.shipping.application.listener;

import com.example.backend.operations.application.event.ShipmentScannedEvent;
import com.example.backend.operations.domain.model.TaskCompletionStatus;
import com.example.backend.shipping.domain.exception.ShipmentNotFoundException;
import com.example.backend.shipping.domain.model.Shipment;
import com.example.backend.shipping.domain.model.ShipmentStatus;
import com.example.backend.shipping.domain.model.valueobject.TrackingNumber;
import com.example.backend.shipping.domain.repository.ShipmentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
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

    @Async
    @Retryable(
            retryFor = {ObjectOptimisticLockingFailureException.class},
            maxAttempts = 3,
            backoff = @Backoff(delay = 100, multiplier = 2)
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