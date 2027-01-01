package pl.wolfship.events;

/**
 * Kafka topics carrying externalized events. Part of the contract between producer and consumers,
 * so both sides refer to the same names.
 */
public final class EventTopics {

    public static final String SHIPMENT_EVENTS = "wolfship.shipment.events";
    public static final String OPERATIONS_EVENTS = "wolfship.operations.events";
    public static final String DELIVERY_CODES = "wolfship.delivery-codes";

    private EventTopics() {
    }
}
