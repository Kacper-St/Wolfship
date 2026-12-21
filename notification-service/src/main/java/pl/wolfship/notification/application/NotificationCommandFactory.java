package pl.wolfship.notification.application;

import pl.wolfship.events.ShipmentCancelledEvent;
import pl.wolfship.events.ShipmentCreatedEvent;
import pl.wolfship.events.ShipmentDelayedEvent;
import pl.wolfship.events.ShipmentScannedEvent;
import pl.wolfship.events.TaskCompletionStatus;
import pl.wolfship.notification.domain.model.Audience;
import pl.wolfship.notification.domain.model.NotificationType;
import pl.wolfship.notification.mail.MailModel;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public class NotificationCommandFactory {

    private static final List<TaskCompletionStatus> MAILED_STAGES = List.of(
            TaskCompletionStatus.PICKED_UP,
            TaskCompletionStatus.IN_HUB,
            TaskCompletionStatus.OUT_FOR_DELIVERY,
            TaskCompletionStatus.DELIVERED);

    /**
     * Builds the receiver confirmation of a new shipment. Events stored before the receiver name and cities
     * were added carry no such fields; their mail shows the tracking number only.
     *
     * @param event created shipment
     * @return notification to send
     */
    public NotificationCommand from(ShipmentCreatedEvent event) {
        Map<String, Object> model = new HashMap<>();
        model.put(MailModel.TRACKING_NUMBER, event.trackingNumber());
        model.put(MailModel.RECEIVER_NAME, event.receiverFullName());
        model.put(MailModel.SENDER_CITY, event.senderCity());
        model.put(MailModel.RECEIVER_CITY, event.receiverCity());
        return new NotificationCommand(event.eventId(), NotificationType.SHIPMENT_CREATED, Audience.RECEIVER,
                event.receiverEmail(), model);
    }

    public NotificationCommand from(ShipmentCancelledEvent event) {
        return new NotificationCommand(event.eventId(), NotificationType.SHIPMENT_CANCELLED, Audience.RECEIVER,
                event.receiverEmail(), Map.of(MailModel.TRACKING_NUMBER, event.trackingNumber()));
    }

    /**
     * Builds the delay notifications. A delay concerns both sides of the shipment, so one event gives one mail
     * to the receiver and one to the sender; each is tracked separately, so a retry does not repeat the mail
     * already sent.
     *
     * @param event delayed shipment
     * @return receiver and sender notifications with the same content
     */
    public List<NotificationCommand> from(ShipmentDelayedEvent event) {
        Map<String, Object> model = Map.of(
                MailModel.TRACKING_NUMBER, event.trackingNumber(),
                MailModel.PROMISED_DELIVERY_DATE, event.promisedDeliveryDate());
        return List.of(
                new NotificationCommand(event.eventId(), NotificationType.SHIPMENT_DELAYED, Audience.RECEIVER,
                        event.receiverEmail(), model),
                new NotificationCommand(event.eventId(), NotificationType.SHIPMENT_DELAYED, Audience.SENDER,
                        event.senderEmail(), model));
    }

    /**
     * Builds the receiver notification for a courier scan. Only the stages shown in the e-mail produce a mail,
     * in the order of its progress bar; transfers between hubs repeat on longer routes and stay visible
     * in the tracking history only.
     *
     * @param event courier scan
     * @return notification to send, or empty when the reached stage is not announced by e-mail
     */
    public Optional<NotificationCommand> from(ShipmentScannedEvent event) {
        if (!MAILED_STAGES.contains(event.completionStatus())) {
            return Optional.empty();
        }
        Map<String, Object> model = Map.of(
                MailModel.TRACKING_NUMBER, event.trackingNumber(),
                MailModel.STATUS, event.completionStatus(),
                MailModel.REACHED_STEP, MAILED_STAGES.indexOf(event.completionStatus()));
        return Optional.of(new NotificationCommand(event.eventId(), NotificationType.SHIPMENT_STATUS_CHANGED,
                Audience.RECEIVER, event.receiverEmail(), model));
    }
}
