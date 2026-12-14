package pl.wolfship.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Published by the operations module when a courier completes a task by scanning the shipment.
 * The shipping module advances the shipment status, tracking appends a history entry
 * and notifications informs the receiver.
 *
 * @param eventId          unique identifier of this event, lets consumers detect a repeated delivery
 * @param occurredAt       moment the producer published the event
 * @param shipmentId       identifier of the scanned shipment
 * @param trackingNumber   public tracking number of the shipment
 * @param completionStatus stage the shipment reached by completing the task
 * @param taskSequence     position of the completed task in the shipment's task chain, starting at 1;
 *                         it orders status changes when events arrive out of order
 * @param courierId       courier who completed the task
 * @param location         human-readable place of the scan, shown in the tracking history
 * @param description      human-readable description of the stage, shown to the receiver
 * @param receiverEmail    receiver address for the status notification
 */
public record ShipmentScannedEvent(
        UUID eventId,
        Instant occurredAt,
        UUID shipmentId,
        String trackingNumber,
        TaskCompletionStatus completionStatus,
        int taskSequence,
        UUID courierId,
        String location,
        String description,
        String receiverEmail
) {}