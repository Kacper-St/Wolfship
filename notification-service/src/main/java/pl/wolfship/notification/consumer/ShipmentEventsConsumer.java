package pl.wolfship.notification.consumer;

import pl.wolfship.events.EventTopics;
import pl.wolfship.events.ReturnToSenderInitiatedEvent;
import pl.wolfship.events.ShipmentCancelledEvent;
import pl.wolfship.events.ShipmentCreatedEvent;
import pl.wolfship.events.ShipmentDelayedEvent;
import pl.wolfship.notification.application.NotificationCommand;
import pl.wolfship.notification.application.NotificationCommandFactory;
import pl.wolfship.notification.application.NotificationDispatcher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Sends receiver and sender notifications for shipment events read from Kafka. Other events on the topic are skipped.
 * Failures are retried by the Kafka error handler and end on the dead letter topic.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = EventTopics.SHIPMENT_EVENTS)
public class ShipmentEventsConsumer {

    private final NotificationDispatcher dispatcher;
    private final NotificationCommandFactory commandFactory;

    @KafkaHandler
    public void onShipmentCreated(ShipmentCreatedEvent event) {
        dispatcher.dispatch(commandFactory.from(event));
    }

    @KafkaHandler
    public void onShipmentCancelled(ShipmentCancelledEvent event) {
        dispatcher.dispatch(commandFactory.from(event));
    }

    @KafkaHandler
    public void onShipmentDelayed(ShipmentDelayedEvent event) {
        for (NotificationCommand command : commandFactory.from(event)) {
            dispatcher.dispatch(command);
        }
    }

    @KafkaHandler
    public void onReturnToSenderInitiated(ReturnToSenderInitiatedEvent event) {
        dispatcher.dispatch(commandFactory.from(event));
    }

    @KafkaHandler(isDefault = true)
    public void skipOtherEvent(Object event) {
        log.debug("Skipping event without notification: {}", event.getClass().getSimpleName());
    }
}
