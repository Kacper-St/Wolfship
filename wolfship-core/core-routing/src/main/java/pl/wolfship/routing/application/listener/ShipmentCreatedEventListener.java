package pl.wolfship.routing.application.listener;

import pl.wolfship.routing.application.RoutingService;
import pl.wolfship.events.RouteCalculationFailedEvent;
import pl.wolfship.events.ShipmentCreatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class ShipmentCreatedEventListener {

    private final RoutingService routingService;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * Starts route calculation for a newly created shipment, asynchronously and only after the shipment
     * has been committed. Any failure left after retries is reported as {@link RouteCalculationFailedEvent},
     * so the shipment does not stay in {@code CREATED} without a route.
     *
     * @param event the created shipment with geocoded coordinates
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onShipmentCreated(ShipmentCreatedEvent event) {
        log.info("Processing routing for shipment: {}", event.trackingNumber());
        try {
            routingService.calculateAndSaveRoute(
                    event.shipmentId(),
                    event.trackingNumber(),
                    event.receiverEmail(),
                    event.senderLat(),
                    event.senderLon(),
                    event.receiverLat(),
                    event.receiverLon()
            );
        } catch (Exception e) {
            handleRoutingFailure(event, e);
        }
    }

    private void handleRoutingFailure(ShipmentCreatedEvent event, Exception e) {
        log.error("Permanent failure to calculate route for shipment: {}", event.trackingNumber(), e);
        eventPublisher.publishEvent(new RouteCalculationFailedEvent(event.shipmentId(), event.trackingNumber()));
    }
}