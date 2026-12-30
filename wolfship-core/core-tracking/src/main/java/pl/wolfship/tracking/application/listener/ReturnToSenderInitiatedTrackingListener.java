package pl.wolfship.tracking.application.listener;

import pl.wolfship.events.ReturnToSenderInitiatedEvent;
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
public class ReturnToSenderInitiatedTrackingListener {

    private final TrackingService trackingService;

    /**
     * Records the start of a return in the tracking history.
     *
     * @param event the return started by the shipping module
     */
    @ApplicationModuleListener
    public void onReturnToSenderInitiated(ReturnToSenderInitiatedEvent event) {
        log.info("Recording RETURNING_TO_SENDER tracking event for: {}", event.trackingNumber());

        trackingService.recordEvent(TrackingEventCommand.builder()
                .sourceEventId(event.eventId())
                .occurredAt(event.occurredAt())
                .shipmentId(event.shipmentId())
                .trackingNumber(event.trackingNumber())
                .status(TrackingStatus.RETURNING_TO_SENDER)
                .build());
    }
}
