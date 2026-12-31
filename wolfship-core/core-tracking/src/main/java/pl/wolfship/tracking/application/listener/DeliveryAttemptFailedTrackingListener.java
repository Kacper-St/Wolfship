package pl.wolfship.tracking.application.listener;

import pl.wolfship.events.DeliveryAttemptFailedEvent;
import pl.wolfship.events.DeliveryFailureReason;
import pl.wolfship.tracking.application.TrackingEventCommand;
import pl.wolfship.tracking.application.TrackingService;
import pl.wolfship.tracking.domain.model.TrackingStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;

@Slf4j
@Component
@RequiredArgsConstructor
public class DeliveryAttemptFailedTrackingListener {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final TrackingService trackingService;

    /**
     * Records a failed delivery with its reason and, when another attempt is planned, its day.
     *
     * @param event failed attempt reported by the operations module
     */
    @ApplicationModuleListener
    public void onDeliveryAttemptFailed(DeliveryAttemptFailedEvent event) {
        log.info("Recording DELIVERY_FAILED tracking event for: {}", event.trackingNumber());

        trackingService.recordEvent(TrackingEventCommand.builder()
                .sourceEventId(event.eventId())
                .occurredAt(event.occurredAt())
                .shipmentId(event.shipmentId())
                .trackingNumber(event.trackingNumber())
                .status(TrackingStatus.DELIVERY_FAILED)
                .direction(event.direction())
                .description(describe(event))
                .build());
    }

    private String describe(DeliveryAttemptFailedEvent event) {
        String failure = TrackingStatus.DELIVERY_FAILED.getDescription() + ": " + describeReason(event.reason());
        if (event.nextAttemptDate() == null) {
            return failure;
        }
        return failure + ". Kolejna próba: " + event.nextAttemptDate().format(DATE_FORMAT);
    }

    private String describeReason(DeliveryFailureReason reason) {
        return switch (reason) {
            case RECIPIENT_ABSENT -> "brak odbiorcy";
            case ACCESS_IMPOSSIBLE -> "brak dostępu do adresu";
            case ADDRESS_NOT_FOUND -> "nie znaleziono adresu";
            case REFUSED -> "odmowa przyjęcia";
        };
    }
}
