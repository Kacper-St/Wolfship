package pl.wolfship.shipping.application.listener;

import pl.wolfship.events.RouteCalculationFailedEvent;
import pl.wolfship.shipping.domain.exception.ShipmentNotFoundException;
import pl.wolfship.shipping.domain.model.Shipment;
import pl.wolfship.shipping.domain.model.ShipmentStatus;
import pl.wolfship.shipping.domain.model.valueobject.TrackingNumber;
import pl.wolfship.shipping.domain.repository.ShipmentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
public class RouteCalculationFailedListener {

    private final ShipmentRepository shipmentRepository;
    private final Clock clock;

    /**
     * Moves the shipment to {@code ROUTING_FAILED} in a new transaction. Runs also without an active transaction
     * ({@code fallbackExecution}), because the failure event is published outside of one. The event is ignored
     * if the shipment has already left {@code CREATED}, for example because it was cancelled in the meantime.
     *
     * @param event failure reported by the routing module
     * @throws ShipmentNotFoundException if the shipment does not exist
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onRouteCalculationFailed(RouteCalculationFailedEvent event) {
        log.info("Marking shipment {} as {}", event.trackingNumber(), ShipmentStatus.ROUTING_FAILED);

        Shipment shipment = shipmentRepository
                .findByTrackingNumber(new TrackingNumber(event.trackingNumber()))
                .orElseThrow(() -> new ShipmentNotFoundException("Shipment not found: " + event.trackingNumber()));

        if (!shipment.getStatus().canTransitionTo(ShipmentStatus.ROUTING_FAILED)) {
            log.warn("Ignoring routing failure for shipment {} in status {}",
                    event.trackingNumber(), shipment.getStatus());
            return;
        }

        shipment.changeStatus(ShipmentStatus.ROUTING_FAILED, clock);
        shipmentRepository.save(shipment);
    }
}
