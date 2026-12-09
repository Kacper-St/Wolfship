package pl.wolfship.operations.application.listener;

import pl.wolfship.operations.application.CourierService;
import pl.wolfship.events.RouteCalculatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class RouteCalculatedEventListener {

    private final CourierService courierService;

    /**
     * Plans courier tasks for a routed shipment, asynchronously and only after the route has been committed.
     * A failure left after retries is logged and not propagated, so it does not affect the routing module.
     *
     * @param event the calculated route of the shipment
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onRouteCalculated(RouteCalculatedEvent event) {
        log.info("Received RouteCalculatedEvent for shipment: {}", event.trackingNumber());

        try {
            courierService.createTasksForRoute(event);
            log.info("Tasks created successfully for shipment: {}", event.trackingNumber());
        } catch (Exception e) {
            log.error("Failed to create tasks for shipment: {}. Error: {}", event.trackingNumber(), e.getMessage(), e);
        }
    }
}