package pl.wolfship.routing.application.listener;

import pl.wolfship.routing.application.RoutingService;
import pl.wolfship.routing.domain.exception.RouteCalculationException;
import pl.wolfship.routing.domain.exception.ZoneNotFoundException;
import pl.wolfship.events.RouteCalculationFailedEvent;
import pl.wolfship.events.RouteDirection;
import pl.wolfship.events.ShipmentCreatedEvent;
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
public class ShipmentCreatedEventListener {

    private final RoutingService routingService;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    /**
     * Starts route calculation for a newly created shipment, asynchronously and only after the shipment
     * has been committed. A business failure (an address outside every zone or hubs without a connection)
     * is reported as {@link RouteCalculationFailedEvent}, so the shipment does not stay in {@code CREATED}
     * without a route. A technical failure leaves the event publication incomplete, so the event can be
     * delivered again instead of marking the shipment as failed. A repeated delivery for a shipment that
     * already has a route is skipped, because its {@code RouteCalculatedEvent} was stored with the route.
     *
     * @param event the created shipment with geocoded coordinates
     */
    @ApplicationModuleListener
    public void onShipmentCreated(ShipmentCreatedEvent event) {
        if (routingService.hasRoute(event.shipmentId(), RouteDirection.OUTBOUND)) {
            log.debug("Route for shipment {} already exists, skipping repeated event", event.trackingNumber());
            return;
        }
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
        } catch (ZoneNotFoundException | RouteCalculationException e) {
            handleRoutingFailure(event, e);
        }
    }

    private void handleRoutingFailure(ShipmentCreatedEvent event, RuntimeException e) {
        log.error("Permanent failure to calculate route for shipment: {}", event.trackingNumber(), e);
        eventPublisher.publishEvent(new RouteCalculationFailedEvent(
                UUID.randomUUID(), Instant.now(clock), event.shipmentId(), event.trackingNumber()));
    }
}