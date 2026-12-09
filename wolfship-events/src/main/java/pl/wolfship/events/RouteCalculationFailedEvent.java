package pl.wolfship.events;

import java.util.UUID;

/**
 * Published by the routing module when no route can be calculated for a new shipment, after retries are exhausted.
 * The shipping module moves the shipment to {@code ROUTING_FAILED} and the tracking module records it in the history,
 * so an administrator can find and resolve it.
 *
 * @param shipmentId     identifier of the shipment that could not be routed
 * @param trackingNumber public tracking number of the shipment
 */
public record RouteCalculationFailedEvent(
        UUID shipmentId,
        String trackingNumber
) {}
