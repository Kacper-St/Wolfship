package pl.wolfship.operations.api.dto;

import pl.wolfship.operations.domain.model.TaskStatus;
import pl.wolfship.operations.domain.model.TaskType;

import java.time.Instant;
import java.util.UUID;

public record TaskResponse(
        UUID id,
        UUID shipmentId,
        String trackingNumber,
        CourierResponse courier,
        TaskType taskType,
        TaskStatus taskStatus,
        UUID zoneId,
        UUID sourceHubId,
        UUID targetHubId,
        Integer sequenceOrder,
        Instant createdAt,
        Instant updatedAt
) {}