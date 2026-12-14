package pl.wolfship.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Published by the shipping module after a shipment has been cancelled and the change is committed.
 * The operations module cancels pending courier tasks, tracking records the cancellation
 * and notifications informs the receiver.
 *
 * @param eventId        unique identifier of this event, lets consumers detect a repeated delivery
 * @param occurredAt     moment the producer published the event
 * @param shipmentId     identifier of the cancelled shipment
 * @param trackingNumber public tracking number of the shipment
 * @param receiverEmail  receiver address for the cancellation notification
 */
public record ShipmentCancelledEvent(
        UUID eventId,
        Instant occurredAt,
        UUID shipmentId,
        String trackingNumber,
        String receiverEmail
) {}