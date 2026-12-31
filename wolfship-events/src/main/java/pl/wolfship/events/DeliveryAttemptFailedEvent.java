package pl.wolfship.events;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Published by the operations module when a courier reports that a shipment could not be delivered. The failed
 * attempt closes its delivery task, so it takes part in the task order just like {@link ShipmentScannedEvent}.
 *
 * @param eventId              unique identifier of this event, lets consumers detect a repeated delivery
 * @param occurredAt           moment the producer published the event
 * @param shipmentId           identifier of the shipment
 * @param trackingNumber       public tracking number of the shipment
 * @param direction            direction in which the shipment was being delivered
 * @param taskSequence         position of the failed delivery task in the shipment's task chain, starting at 1
 * @param attemptNumber        number of the attempt in this direction, starting at 1
 * @param reason               reason reported by the courier
 * @param courierId            courier who reported the failure
 * @param nextAttemptDate      day of the next attempt, or {@code null} when there will be none
 * @param returnToSender       {@code true} when attempts to the receiver are over and the shipment goes back
 * @param requiresIntervention {@code true} when attempts to return the shipment to the sender are over
 * @param recipientEmail       address of the person the shipment was being delivered to
 */
public record DeliveryAttemptFailedEvent(
        UUID eventId,
        Instant occurredAt,
        UUID shipmentId,
        String trackingNumber,
        RouteDirection direction,
        int taskSequence,
        int attemptNumber,
        DeliveryFailureReason reason,
        UUID courierId,
        LocalDate nextAttemptDate,
        boolean returnToSender,
        boolean requiresIntervention,
        String recipientEmail
) {}
