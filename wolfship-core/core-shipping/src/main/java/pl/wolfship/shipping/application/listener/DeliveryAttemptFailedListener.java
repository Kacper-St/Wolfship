package pl.wolfship.shipping.application.listener;

import pl.wolfship.events.DeliveryAttemptFailedEvent;
import pl.wolfship.events.ReturnToSenderInitiatedEvent;
import pl.wolfship.events.RouteDirection;
import pl.wolfship.shipping.domain.exception.ShipmentNotFoundException;
import pl.wolfship.shipping.domain.model.Shipment;
import pl.wolfship.shipping.domain.model.ShipmentStatus;
import pl.wolfship.shipping.domain.model.valueobject.TrackingNumber;
import pl.wolfship.shipping.domain.repository.ShipmentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class DeliveryAttemptFailedListener {

    private final ShipmentRepository shipmentRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    /**
     * Applies a failed delivery to the shipment, in a new transaction and in task order, just like a scan.
     * When attempts to the receiver are over, the shipment starts its way back and
     * {@link ReturnToSenderInitiatedEvent} is published in the same transaction. A failure during a return keeps
     * the status, because the shipment is still on its way to the sender.
     *
     * @param event failed attempt reported by the operations module
     * @throws ShipmentNotFoundException if the shipment does not exist
     * @throws pl.wolfship.shipping.domain.exception.ScanOutOfOrderException if an earlier scan is still missing
     */
    @ApplicationModuleListener
    public void onDeliveryAttemptFailed(DeliveryAttemptFailedEvent event) {
        log.info("Applying failed delivery attempt {} of shipment {}", event.attemptNumber(), event.trackingNumber());

        Shipment shipment = shipmentRepository
                .findByTrackingNumber(new TrackingNumber(event.trackingNumber()))
                .orElseThrow(() -> new ShipmentNotFoundException("Shipment not found: " + event.trackingNumber()));

        if (!shipment.applyScan(event.taskSequence(), resolveTargetStatus(event), clock)) {
            log.debug("Ignoring failed attempt of task {} for shipment {} in status {}, last applied task {}",
                    event.taskSequence(), event.trackingNumber(), shipment.getStatus(), shipment.getLastTaskSequence());
            return;
        }

        shipmentRepository.save(shipment);
        if (event.returnToSender()) {
            publishReturnInitiated(shipment, event);
        }
    }

    private ShipmentStatus resolveTargetStatus(DeliveryAttemptFailedEvent event) {
        if (event.direction() == RouteDirection.RETURN) {
            return null;
        }
        return event.returnToSender() ? ShipmentStatus.RETURNING_TO_SENDER : ShipmentStatus.DELIVERY_FAILED;
    }

    private void publishReturnInitiated(Shipment shipment, DeliveryAttemptFailedEvent event) {
        eventPublisher.publishEvent(new ReturnToSenderInitiatedEvent(
                UUID.randomUUID(),
                Instant.now(clock),
                shipment.getId(),
                event.trackingNumber(),
                event.reason(),
                shipment.getSenderAddress().email()
        ));
    }
}
