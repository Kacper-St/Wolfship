package pl.wolfship.events;

/**
 * Shipment stage reached by completing a courier task, shared between modules through {@link ShipmentScannedEvent}.
 * Each consuming module maps it onto its own status model.
 */
public enum TaskCompletionStatus {
    PICKED_UP,
    IN_HUB,
    IN_TRANSIT,
    OUT_FOR_DELIVERY,
    DELIVERED,
    RETURNED_TO_SENDER
}