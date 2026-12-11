package pl.wolfship.tracking.application.listener;

import pl.wolfship.events.ShipmentCancelledEvent;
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
public class ShipmentCancelledTrackingListener {

    private final TrackingService trackingService;

    @ApplicationModuleListener
    public void onShipmentCancelled(ShipmentCancelledEvent event) {
        log.info("Recording CANCELLED tracking event for: {}", event.trackingNumber());

        trackingService.recordEvent(TrackingEventCommand.builder()
                .sourceEventId(event.eventId())
                .occurredAt(event.occurredAt())
                .shipmentId(event.shipmentId())
                .trackingNumber(event.trackingNumber())
                .status(TrackingStatus.CANCELLED)
                .description("Paczka anulowana przez nadawcę")
                .build());
    }
}