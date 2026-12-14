package pl.wolfship.notifications.application.listener;

import pl.wolfship.events.EventTopics;
import pl.wolfship.events.ShipmentCancelledEvent;
import pl.wolfship.events.ShipmentCreatedEvent;
import pl.wolfship.notifications.application.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Sends receiver notifications for shipment events read from Kafka. Other events on the topic are skipped.
 * Failures are retried by the Kafka error handler and end on the dead letter topic.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = EventTopics.SHIPMENT_EVENTS, groupId = NotificationListeners.GROUP_ID)
public class ShipmentEventsListener {

    private final NotificationService notificationService;

    @KafkaHandler
    public void onShipmentCreated(ShipmentCreatedEvent event) {
        log.info("Sending creation notification for: {}", event.trackingNumber());
        notificationService.notifyShipmentCreated(event.eventId(), event.receiverEmail(), event.trackingNumber());
    }

    @KafkaHandler
    public void onShipmentCancelled(ShipmentCancelledEvent event) {
        log.info("Sending cancellation notification for: {}", event.trackingNumber());
        notificationService.notifyShipmentCancelled(event.eventId(), event.receiverEmail(), event.trackingNumber());
    }

    @KafkaHandler(isDefault = true)
    public void skipOtherEvent(Object event) {
        log.debug("Skipping event without notification: {}", event.getClass().getSimpleName());
    }
}
