package pl.wolfship.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Published by the routing module when no route can be calculated for a new shipment.
 * The shipping module moves the shipment to {@code ROUTING_FAILED} and the tracking module records it in the history,
 * so an administrator can find and resolve it.
 *
 * @param eventId        unique identifier of this event, lets consumers detect a repeated delivery
 * @param occurredAt     moment the producer published the event
 * @param shipmentId     identifier of the shipment that could not be routed
 * @param trackingNumber public tracking number of the shipment
 */
public record RouteCalculationFailedEvent(
        UUID eventId,
        Instant occurredAt,
        UUID shipmentId,
        String trackingNumber
) {}
