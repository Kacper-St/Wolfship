package pl.wolfship.operations.application.listener;

import pl.wolfship.operations.application.CourierService;
import pl.wolfship.events.RouteCalculatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class RouteCalculatedEventListener {

    private final CourierService courierService;

    /**
     * Plans courier tasks for a routed shipment, asynchronously and only after the route has been committed.
     * A failure leaves the event publication incomplete, so the event can be delivered again.
     *
     * @param event the calculated route of the shipment
     */
    @ApplicationModuleListener
    public void onRouteCalculated(RouteCalculatedEvent event) {
        log.info("Received RouteCalculatedEvent for shipment: {}", event.trackingNumber());
        courierService.createTasksForRoute(event);
        log.info("Tasks created successfully for shipment: {}", event.trackingNumber());
    }
}