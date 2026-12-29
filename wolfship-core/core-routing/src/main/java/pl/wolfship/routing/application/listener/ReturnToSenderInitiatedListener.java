package pl.wolfship.routing.application.listener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;
import pl.wolfship.events.ReturnToSenderInitiatedEvent;
import pl.wolfship.events.RouteDirection;
import pl.wolfship.routing.application.RoutingService;

@Slf4j
@Component
@RequiredArgsConstructor
public class ReturnToSenderInitiatedListener {

    private final RoutingService routingService;

    /**
     * Calculates the return route of a shipment, asynchronously and only after the return has been committed.
     * A failure leaves the event publication incomplete, so the event can be delivered again. A repeated delivery
     * for a shipment that already has a return route is skipped.
     *
     * @param event the return started by the shipping module
     */
    @ApplicationModuleListener
    public void onReturnToSenderInitiated(ReturnToSenderInitiatedEvent event) {
        if (routingService.hasRoute(event.shipmentId(), RouteDirection.RETURN)) {
            log.debug("Return route for shipment {} already exists, skipping repeated event", event.trackingNumber());
            return;
        }
        routingService.calculateReturnRoute(event.shipmentId(), event.trackingNumber(), event.senderEmail());
    }
}
