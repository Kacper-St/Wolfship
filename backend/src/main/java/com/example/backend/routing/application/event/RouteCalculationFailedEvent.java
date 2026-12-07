package com.example.backend.routing.application.event;

import java.util.UUID;

public record RouteCalculationFailedEvent(
        UUID shipmentId,
        String trackingNumber
) {}
