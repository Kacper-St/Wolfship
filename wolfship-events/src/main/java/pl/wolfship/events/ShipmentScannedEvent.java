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
 * @param direction        direction in which the shipment travels, or {@code null} in events stored before returns existed
 * @param completionStatus stage the shipment reached by completing the task
 * @param taskSequence     position of the completed task in the shipment's task chain, starting at 1;
 *                         it orders status changes when events arrive out of order
 * @param courierId       courier who completed the task
 * @param hubId            hub the shipment is in after the scan or has just left for delivery,
 *                         or {@code null} when the scan took place outside a hub
 * @param location         human-readable place of the scan, shown in the tracking history
 * @param receiverEmail    address for the status notification: the receiver, or the sender of a returned shipment
 * @param manuallyConfirmed whether an administrator confirmed the delivery instead of a courier scan,
 *                         or {@code null} in events stored before manual confirmation existed
 */
public record ShipmentScannedEvent(
        UUID eventId,
        Instant occurredAt,
        UUID shipmentId,
        String trackingNumber,
        RouteDirection direction,
        TaskCompletionStatus completionStatus,
        int taskSequence,
        UUID courierId,
        UUID hubId,
        String location,
        String receiverEmail,
        Boolean manuallyConfirmed
) {}