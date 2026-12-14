package pl.wolfship.tracking.application;

import pl.wolfship.tracking.domain.model.TrackingStatus;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

/**
 * Data of a single tracking history entry to record.
 *
 * @param sourceEventId  identifier of the event the entry comes from, required to skip a repeated delivery
 * @param occurredAt     moment the source event happened, required to order the history
 * @param shipmentId    identifier of the shipment, required
 * @param trackingNumber public tracking number, required
 * @param status         stage of the shipment, required
 * @param description    human-readable description shown to the receiver
 * @param location       human-readable place of the event, optional
 */
@Builder
public record TrackingEventCommand(
        UUID sourceEventId,
        Instant occurredAt,
        UUID shipmentId,
        String trackingNumber,
        TrackingStatus status,
        String description,
        String location
) {
    public TrackingEventCommand {
        if (sourceEventId == null) {
            throw new IllegalArgumentException("Source event id is required");
        }
        if (occurredAt == null) {
            throw new IllegalArgumentException("Occurrence time is required");
        }
        if (shipmentId == null) {
            throw new IllegalArgumentException("Shipment id is required");
        }
        if (trackingNumber == null || trackingNumber.isBlank()) {
            throw new IllegalArgumentException("Tracking number is required");
        }
        if (status == null) {
            throw new IllegalArgumentException("Status is required");
        }
    }
}
