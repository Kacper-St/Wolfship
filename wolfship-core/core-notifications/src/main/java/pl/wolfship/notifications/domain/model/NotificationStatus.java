package pl.wolfship.notifications.domain.model;

public enum NotificationStatus {
    CREATED,
    PICKED_UP,
    IN_HUB,
    IN_TRANSIT,
    OUT_FOR_DELIVERY,
    DELIVERED,
    CANCELLED
}