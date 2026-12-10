package pl.wolfship.notifications.application.listener;

import pl.wolfship.events.ShipmentCancelledEvent;
import pl.wolfship.notifications.application.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ShipmentCancelledNotificationListener {

    private final NotificationService notificationService;

    @ApplicationModuleListener
    public void onShipmentCancelled(ShipmentCancelledEvent event) {
        log.info("Sending cancellation notification for: {}", event.trackingNumber());

        notificationService.notifyShipmentCancelled(
                event.receiverEmail(),
                event.trackingNumber()
        );
    }
}