package pl.wolfship.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Published by the shipping module when delivery to the receiver has failed for good and the shipment goes back
 * to its sender. The routing module reacts to it by calculating the return route.
 *
 * @param eventId        unique identifier of this event, lets consumers detect a repeated delivery
 * @param occurredAt     moment the producer published the event
 * @param shipmentId     identifier of the returned shipment
 * @param trackingNumber public tracking number of the shipment
 * @param reason         reason of the last failed delivery attempt
 * @param senderEmail    sender address, notified about the return
 */
public record ReturnToSenderInitiatedEvent(
        UUID eventId,
        Instant occurredAt,
        UUID shipmentId,
        String trackingNumber,
        DeliveryFailureReason reason,
        String senderEmail
) {}
