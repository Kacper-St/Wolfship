package pl.wolfship.events;

/**
 * Logical names of externalized events, sent in the type header of each Kafka record. Producer and consumers map
 * them to their own classes, so moving an event class to another package does not break stored records.
 */
public final class EventTypes {

    public static final String SHIPMENT_CREATED = "ShipmentCreated";
    public static final String SHIPMENT_CANCELLED = "ShipmentCancelled";
    public static final String ROUTE_CALCULATION_FAILED = "RouteCalculationFailed";
    public static final String SHIPMENT_SCANNED = "ShipmentScanned";
    public static final String SHIPMENT_DELAYED = "ShipmentDelayed";
    public static final String DELIVERY_ATTEMPT_FAILED = "DeliveryAttemptFailed";
    public static final String RETURN_TO_SENDER_INITIATED = "ReturnToSenderInitiated";
    public static final String DELIVERY_CODE_ISSUED = "DeliveryCodeIssued";

    private EventTypes() {
    }
}
