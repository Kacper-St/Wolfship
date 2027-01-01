package pl.wolfship.tracking.application.listener;

import pl.wolfship.events.ShipmentScannedEvent;
import pl.wolfship.events.TaskCompletionStatus;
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
public class ShipmentScannedTrackingListener {

    private static final String MANUAL_CONFIRMATION = "Doręczenie potwierdzone przez administratora";

    private final TrackingService trackingService;

    @ApplicationModuleListener
    public void onShipmentScanned(ShipmentScannedEvent event) {
        log.info("Recording tracking event for: {}", event.trackingNumber());

        trackingService.recordEvent(TrackingEventCommand.builder()
                .sourceEventId(event.eventId())
                .occurredAt(event.occurredAt())
                .shipmentId(event.shipmentId())
                .trackingNumber(event.trackingNumber())
                .status(mapToTrackingStatus(event.completionStatus()))
                .direction(event.direction())
                .description(Boolean.TRUE.equals(event.manuallyConfirmed()) ? MANUAL_CONFIRMATION : null)
                .hubId(event.hubId())
                .location(event.location())
                .build());
    }

    private TrackingStatus mapToTrackingStatus(TaskCompletionStatus status) {
        return switch (status) {
            case PICKED_UP -> TrackingStatus.PICKED_UP;
            case IN_HUB -> TrackingStatus.IN_HUB;
            case IN_TRANSIT -> TrackingStatus.IN_TRANSIT;
            case OUT_FOR_DELIVERY -> TrackingStatus.OUT_FOR_DELIVERY;
            case DELIVERED -> TrackingStatus.DELIVERED;
            case RETURNED_TO_SENDER -> TrackingStatus.RETURNED_TO_SENDER;
        };
    }
}