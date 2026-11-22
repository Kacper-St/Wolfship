package pl.wolfship.events;

import java.util.UUID;

public record ShipmentScannedEvent(
        UUID shipmentId,
        String trackingNumber,
        TaskCompletionStatus completionStatus,
        UUID courierId,
        String location,
        String description,
        String receiverEmail
) {}