package pl.wolfship.tracking.api.dto;

import pl.wolfship.tracking.domain.model.TrackingStatus;

import java.time.Instant;

public record TrackingEventResponse(
        String trackingNumber,
        TrackingStatus status,
        String description,
        String location,
        Instant occurredAt,
        Instant createdAt
) {}