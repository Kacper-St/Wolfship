package pl.wolfship.tracking.application.listener;

import pl.wolfship.events.DeliveryCodeIssuedEvent;
import pl.wolfship.tracking.application.TrackingEventCommand;
import pl.wolfship.tracking.application.TrackingService;
import pl.wolfship.tracking.domain.model.TrackingStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Appends the dispatch of a delivery code to the tracking history. The history is public, so the entry carries
 * neither the code nor the recipient.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeliveryCodeIssuedTrackingListener {

    private final TrackingService trackingService;

    @ApplicationModuleListener
    public void onDeliveryCodeIssued(DeliveryCodeIssuedEvent event) {
        log.info("Recording DELIVERY_CODE_SENT tracking event for: {}", event.trackingNumber());

        trackingService.recordEvent(TrackingEventCommand.builder()
                .sourceEventId(event.eventId())
                .occurredAt(event.occurredAt())
                .shipmentId(event.shipmentId())
                .trackingNumber(event.trackingNumber())
                .status(TrackingStatus.DELIVERY_CODE_SENT)
                .direction(event.direction())
                .build());
    }
}
