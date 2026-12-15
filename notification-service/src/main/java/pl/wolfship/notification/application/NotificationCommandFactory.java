package pl.wolfship.notification.application;

import pl.wolfship.events.ShipmentCancelledEvent;
import pl.wolfship.events.ShipmentCreatedEvent;
import pl.wolfship.events.ShipmentScannedEvent;
import pl.wolfship.notification.domain.model.Audience;
import pl.wolfship.notification.domain.model.NotificationType;
import pl.wolfship.notification.mail.MailModel;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class NotificationCommandFactory {

    public NotificationCommand from(ShipmentCreatedEvent event) {
        return new NotificationCommand(event.eventId(), NotificationType.SHIPMENT_CREATED, Audience.RECEIVER,
                event.receiverEmail(), Map.of(MailModel.TRACKING_NUMBER, event.trackingNumber()));
    }

    public NotificationCommand from(ShipmentCancelledEvent event) {
        return new NotificationCommand(event.eventId(), NotificationType.SHIPMENT_CANCELLED, Audience.RECEIVER,
                event.receiverEmail(), Map.of(MailModel.TRACKING_NUMBER, event.trackingNumber()));
    }

    public NotificationCommand from(ShipmentScannedEvent event) {
        Map<String, Object> model = Map.of(
                MailModel.TRACKING_NUMBER, event.trackingNumber(),
                MailModel.STATUS, event.completionStatus(),
                MailModel.DESCRIPTION, event.description());
        return new NotificationCommand(event.eventId(), NotificationType.SHIPMENT_STATUS_CHANGED, Audience.RECEIVER,
                event.receiverEmail(), model);
    }
}
