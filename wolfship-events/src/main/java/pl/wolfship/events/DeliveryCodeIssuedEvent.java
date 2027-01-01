package pl.wolfship.events;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Published by the operations module when a one-time delivery code has been issued. This event is the only place
 * where the code exists in plain text, so it goes to a separate topic with a short retention.
 *
 * @param eventId        unique identifier of this event, lets consumers detect a repeated delivery
 * @param occurredAt     moment the producer published the event
 * @param shipmentId     identifier of the shipment
 * @param trackingNumber public tracking number of the shipment
 * @param direction      whether the shipment is being delivered to the receiver or back to the sender
 * @param recipientEmail address the code has to be sent to
 * @param code           plain delivery code, must never be logged or stored
 * @param validOn        the only day the code is valid on
 */
public record DeliveryCodeIssuedEvent(
        UUID eventId,
        Instant occurredAt,
        UUID shipmentId,
        String trackingNumber,
        RouteDirection direction,
        String recipientEmail,
        String code,
        LocalDate validOn
) {

    /**
     * Leaves out the code and the recipient, because events end up in logs.
     */
    @Override
    public String toString() {
        return "DeliveryCodeIssuedEvent[eventId=" + eventId + ", shipmentId=" + shipmentId
                + ", trackingNumber=" + trackingNumber + ", validOn=" + validOn + "]";
    }
}
