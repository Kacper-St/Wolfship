package com.example.backend.tracking.api.dto;

import com.example.backend.tracking.domain.model.TrackingStatus;

import java.time.Instant;

public record TrackingEventResponse(
        String trackingNumber,
        TrackingStatus status,
        String description,
        String location,
        Instant createdAt
) {}