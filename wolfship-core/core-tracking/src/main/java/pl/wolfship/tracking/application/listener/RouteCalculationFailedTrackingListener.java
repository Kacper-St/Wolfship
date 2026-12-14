package pl.wolfship.tracking.application.listener;

import pl.wolfship.events.RouteCalculationFailedEvent;
import pl.wolfship.tracking.application.TrackingEventCommand;
import pl.wolfship.tracking.application.TrackingService;
import pl.wolfship.tracking.domain.model.TrackingStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class RouteCalculationFailedTrackingListener {

    private final TrackingService trackingService;

    /**
     * Records a routing failure in the tracking history.
     *
     * @param event failure reported by the routing module
     */
    @ApplicationModuleListener
    public void onRouteCalculationFailed(RouteCalculationFailedEvent event) {
        log.info("Recording ROUTING_FAILED tracking event for: {}", event.trackingNumber());

        trackingService.recordEvent(TrackingEventCommand.builder()
                .sourceEventId(event.eventId())
                .occurredAt(event.occurredAt())
                .shipmentId(event.shipmentId())
                .trackingNumber(event.trackingNumber())
                .status(TrackingStatus.ROUTING_FAILED)
                .description("Nie udało się wyznaczyć trasy przesyłki")
                .build());
    }
}
