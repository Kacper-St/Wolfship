package pl.wolfship.notification.consumer;

import pl.wolfship.events.DeliveryCodeIssuedEvent;
import pl.wolfship.events.EventTopics;
import pl.wolfship.notification.application.NotificationCommandFactory;
import pl.wolfship.notification.application.NotificationDispatcher;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Sends one-time delivery codes read from their own Kafka topic, which keeps the plain codes only for a short time.
 * Failures are retried by the Kafka error handler and end on the dead letter topic.
 */
@Component
@RequiredArgsConstructor
@KafkaListener(topics = EventTopics.DELIVERY_CODES)
public class DeliveryCodesConsumer {

    private final NotificationDispatcher dispatcher;
    private final NotificationCommandFactory commandFactory;

    @KafkaHandler
    public void onDeliveryCodeIssued(DeliveryCodeIssuedEvent event) {
        dispatcher.dispatch(commandFactory.from(event));
    }
}
