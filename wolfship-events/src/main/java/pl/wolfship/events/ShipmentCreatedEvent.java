package pl.wolfship.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Published by the shipping module after a new shipment, with geocoded addresses and an uploaded label,
 * has been stored. It starts the asynchronous flow: routing calculates the route, tracking records
 * the first history entry and notifications sends the confirmation to the receiver.
 *
 * @param eventId        unique identifier of this event, lets consumers detect a repeated delivery
 * @param occurredAt     moment the producer published the event
 * @param shipmentId     identifier of the created shipment
 * @param trackingNumber public tracking number of the shipment
 * @param senderId       identifier of the user who created the shipment
 * @param receiverEmail  receiver address for notifications
 * @param receiverLat    latitude of the receiver address in WGS 84
 * @param receiverLon    longitude of the receiver address in WGS 84
 * @param senderLat      latitude of the sender address in WGS 84
 * @param senderLon      longitude of the sender address in WGS 84
 * @param labelUrl       storage key of the generated PDF label
 */
public record ShipmentCreatedEvent(
        UUID eventId,
        Instant occurredAt,
        UUID shipmentId,
        String trackingNumber,
        UUID senderId,
        String receiverEmail,
        double receiverLat,
        double receiverLon,
        double senderLat,
        double senderLon,
        String labelUrl
) {}
