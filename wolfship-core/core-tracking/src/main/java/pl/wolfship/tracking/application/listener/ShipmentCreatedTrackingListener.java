package pl.wolfship.tracking.application.listener;

import pl.wolfship.events.ShipmentCreatedEvent;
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
public class ShipmentCreatedTrackingListener {

    private final TrackingService trackingService;

    @ApplicationModuleListener
    public void onShipmentCreated(ShipmentCreatedEvent event) {
        log.info("Recording CREATED tracking event for: {}", event.trackingNumber());

        trackingService.recordEvent(TrackingEventCommand.builder()
                .sourceEventId(event.eventId())
                .occurredAt(event.occurredAt())
                .shipmentId(event.shipmentId())
                .trackingNumber(event.trackingNumber())
                .status(TrackingStatus.CREATED)
                .description("Paczka przyjęta w systemie")
                .build());
    }
}