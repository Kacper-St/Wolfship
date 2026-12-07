package pl.wolfship.events;

import java.util.UUID;

public record RouteCalculationFailedEvent(
        UUID shipmentId,
        String trackingNumber
) {}
