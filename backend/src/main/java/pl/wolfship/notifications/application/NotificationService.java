package pl.wolfship.notifications.application;

import pl.wolfship.notifications.domain.model.NotificationStatus;

public interface NotificationService {
    void notifyShipmentCreated(String to, String trackingNumber, String labelUrl);
    void notifyStatusChanged(String to, String trackingNumber, NotificationStatus status, String description);
    void notifyShipmentCancelled(String to, String trackingNumber);
}