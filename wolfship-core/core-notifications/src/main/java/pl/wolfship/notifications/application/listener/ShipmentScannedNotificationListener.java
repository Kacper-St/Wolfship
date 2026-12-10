package pl.wolfship.notifications.application.listener;

import pl.wolfship.events.ShipmentScannedEvent;
import pl.wolfship.notifications.application.NotificationService;
import pl.wolfship.notifications.domain.model.NotificationStatus;
import pl.wolfship.events.TaskCompletionStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ShipmentScannedNotificationListener {

    private final NotificationService notificationService;

    @ApplicationModuleListener
    public void onShipmentScanned(ShipmentScannedEvent event) {
        log.info("Sending status notification for: {}", event.trackingNumber());

        NotificationStatus status = mapToNotificationStatus(event.completionStatus());

        notificationService.notifyStatusChanged(
                event.receiverEmail(),
                event.trackingNumber(),
                status,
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
            case CANCELLED -> NotificationStatus.CANCELLED;
        };
    }
}