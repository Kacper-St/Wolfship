package pl.wolfship.notifications.application.listener;

import pl.wolfship.events.ShipmentCreatedEvent;
import pl.wolfship.notifications.application.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ShipmentCreatedNotificationListener {

    private final NotificationService notificationService;

    @ApplicationModuleListener
    public void onShipmentCreated(ShipmentCreatedEvent event) {
        log.info("Sending creation notification for: {}", event.trackingNumber());
        notificationService.notifyShipmentCreated(
                event.receiverEmail(),
                event.trackingNumber(),
                event.labelUrl()
        );
    }
}