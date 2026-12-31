package pl.wolfship.notification.consumer;

import pl.wolfship.events.DeliveryAttemptFailedEvent;
import pl.wolfship.events.EventTopics;
import pl.wolfship.events.ShipmentScannedEvent;
import pl.wolfship.notification.application.NotificationCommandFactory;
import pl.wolfship.notification.application.NotificationDispatcher;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Sends receiver and sender notifications for courier scans and failed deliveries read from Kafka.
 * Failures are retried by the Kafka error handler and end on the dead letter topic.
 */
@Component
@RequiredArgsConstructor
@KafkaListener(topics = EventTopics.OPERATIONS_EVENTS)
public class OperationsEventsConsumer {

    private final NotificationDispatcher dispatcher;
    private final NotificationCommandFactory commandFactory;

    @KafkaHandler
    public void onShipmentScanned(ShipmentScannedEvent event) {
        commandFactory.from(event).ifPresent(dispatcher::dispatch);
    }

    @KafkaHandler
    public void onDeliveryAttemptFailed(DeliveryAttemptFailedEvent event) {
        dispatcher.dispatch(commandFactory.from(event));
    }
}
