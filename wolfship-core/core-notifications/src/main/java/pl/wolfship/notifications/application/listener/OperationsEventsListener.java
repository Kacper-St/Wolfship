package pl.wolfship.notifications.application.listener;

import pl.wolfship.events.EventTopics;
import pl.wolfship.events.ShipmentScannedEvent;
import pl.wolfship.events.TaskCompletionStatus;
import pl.wolfship.notifications.application.NotificationService;
import pl.wolfship.notifications.domain.model.NotificationStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Sends receiver notifications for courier scans read from Kafka.
 * Failures are retried by the Kafka error handler and end on the dead letter topic.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = EventTopics.OPERATIONS_EVENTS, groupId = NotificationListeners.GROUP_ID)
public class OperationsEventsListener {

    private final NotificationService notificationService;

    @KafkaHandler
    public void onShipmentScanned(ShipmentScannedEvent event) {
        log.info("Sending status notification for: {}", event.trackingNumber());

        notificationService.notifyStatusChanged(
                event.eventId(),
                event.receiverEmail(),
                event.trackingNumber(),
                mapToNotificationStatus(event.completionStatus()),
                event.description()
        );
    }

    private NotificationStatus mapToNotificationStatus(TaskCompletionStatus status) {
        return switch (status) {
            case PICKED_UP -> NotificationStatus.PICKED_UP;
            case IN_HUB -> NotificationStatus.IN_HUB;
            case IN_TRANSIT -> NotificationStatus.IN_TRANSIT;
            case OUT_FOR_DELIVERY -> NotificationStatus.OUT_FOR_DELIVERY;
            case DELIVERED -> NotificationStatus.DELIVERED;
        };
    }
}
