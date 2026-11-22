package pl.wolfship.events;

import java.util.UUID;

public record ShipmentCancelledEvent(
        UUID shipmentId,
        String trackingNumber,
        String receiverEmail
) {}