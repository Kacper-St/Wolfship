package pl.wolfship.events;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Published by the routing module after a route for a new shipment has been calculated and stored.
 * The operations module reacts to it by creating the courier task chain for the shipment.
 *
 * @param eventId        unique identifier of this event, lets consumers detect a repeated delivery
 * @param occurredAt     moment the producer published the event
 * @param shipmentId     identifier of the routed shipment
 * @param trackingNumber public tracking number of the shipment
 * @param sourceZoneId   zone containing the sender address
 * @param targetZoneId   zone containing the receiver address
 * @param sourceHubId    hub serving the source zone, first element of {@code hubSequence}
 * @param targetHubId    hub serving the target zone, last element of {@code hubSequence}
 * @param hubSequence    ordered hubs the shipment travels through, from source to target hub;
 *                       a single element when both zones share one hub
 * @param recipientEmail address notified about the shipment, copied into the created tasks
 */
public record RouteCalculatedEvent(
        UUID eventId,
        Instant occurredAt,
        UUID shipmentId,
        String trackingNumber,
        UUID sourceZoneId,
        UUID targetZoneId,
        UUID sourceHubId,
        UUID targetHubId,
        List<UUID> hubSequence,
        String recipientEmail
) {}