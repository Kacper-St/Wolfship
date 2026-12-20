package pl.wolfship.events;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Published by the shipping module once, when an active shipment has not been delivered by its promised date.
 * The delay is a flag next to the status, so the shipment keeps moving through its route. Tracking records
 * the delay and notifications informs the sender and the receiver.
 *
 * @param eventId              unique identifier of this event, lets consumers detect a repeated delivery
 * @param occurredAt           moment the delay was detected
 * @param shipmentId           identifier of the delayed shipment
 * @param trackingNumber       public tracking number of the shipment
 * @param promisedDeliveryDate delivery date promised when the shipment was created
 * @param receiverEmail        receiver address for the delay notification
 * @param senderEmail          sender address for the delay notification
 */
public record ShipmentDelayedEvent(
        UUID eventId,
        Instant occurredAt,
        UUID shipmentId,
        String trackingNumber,
        LocalDate promisedDeliveryDate,
        String receiverEmail,
        String senderEmail
) {}
