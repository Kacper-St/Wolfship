package pl.wolfship.operations.api.dto;

import pl.wolfship.events.DeliveryFailureReason;

import java.time.Instant;
import java.util.UUID;

public record EscalationResponse(
        String trackingNumber,
        UUID courierId,
        int attemptNumber,
        DeliveryFailureReason reason,
        String note,
        Instant attemptedAt
) {}
