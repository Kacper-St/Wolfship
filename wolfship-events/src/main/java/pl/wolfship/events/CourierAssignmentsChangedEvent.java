package pl.wolfship.events;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Published by the operations module when couriers have been assigned to the pickup or delivery of a shipment.
 * Carries all current stops, not only the changed ones, so a consumer replaces what it knew before.
 * The shipping module uses it to show a courier only the addresses the courier has to visit.
 *
 * @param eventId    unique identifier of this event, lets consumers detect a repeated delivery
 * @param occurredAt moment the producer published the event, decides which of two events is newer
 * @param shipmentId identifier of the shipment
 * @param stops      all current stops of the shipment, never empty
 */
public record CourierAssignmentsChangedEvent(
        UUID eventId,
        Instant occurredAt,
        UUID shipmentId,
        List<CourierStop> stops
) {}
