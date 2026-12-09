package pl.wolfship.tracking.application;

import pl.wolfship.tracking.domain.model.TrackingStatus;
import lombok.Builder;

import java.util.UUID;

/**
 * Data of a single tracking history entry to record.
 *
 * @param shipmentId     identifier of the shipment, required
 * @param trackingNumber public tracking number, required
 * @param status         stage of the shipment, required
 * @param description    human-readable description shown to the receiver
 * @param location       human-readable place of the event, optional
 */
@Builder
public record TrackingEventCommand(
        UUID shipmentId,
        String trackingNumber,
        TrackingStatus status,
        String description,
        String location
) {
    public TrackingEventCommand {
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