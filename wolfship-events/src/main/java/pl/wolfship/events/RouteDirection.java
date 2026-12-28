package pl.wolfship.events;

/**
 * Direction in which a shipment travels: to the receiver, or back to the sender after a failed delivery.
 */
public enum RouteDirection {
    OUTBOUND,
    RETURN
}
