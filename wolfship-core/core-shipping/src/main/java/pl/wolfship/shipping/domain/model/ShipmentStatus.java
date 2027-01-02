package pl.wolfship.shipping.domain.model;

import pl.wolfship.events.StopAddress;

import java.util.EnumSet;
import java.util.Set;

/**
 * Lifecycle of a shipment. The allowed transitions form the business state machine;
 * terminal states are {@code DELIVERED}, {@code RETURNED_TO_SENDER} and {@code CANCELLED}.
 */
public enum ShipmentStatus {
    CREATED,
    ROUTING_FAILED,
    PICKED_UP,
    IN_HUB,
    IN_TRANSIT,
    OUT_FOR_DELIVERY,
    DELIVERED,
    DELIVERY_FAILED,
    RETURNING_TO_SENDER,
    RETURNED_TO_SENDER,
    CANCELLED;

    /**
     * Tells whether the shipment may move from this status to the target one. {@code IN_TRANSIT} may repeat,
     * because a route can lead through several line-haul legs.
     *
     * @param target the requested next status
     * @return {@code true} if the transition is allowed
     */
    public boolean canTransitionTo(ShipmentStatus target) {
        return allowedTargets().contains(target);
    }

    public boolean isTerminal() {
        return allowedTargets().isEmpty();
    }

    /**
     * Tells whether the delivery promise applies in this status. It stops in terminal statuses,
     * for shipments going back to the sender and for shipments with failed routing, which an administrator
     * resolves separately.
     *
     * @return {@code true} if a shipment in this status can become delayed
     */
    public boolean isSlaTracked() {
        return switch (this) {
            case CREATED, PICKED_UP, IN_HUB, IN_TRANSIT, OUT_FOR_DELIVERY, DELIVERY_FAILED -> true;
            case ROUTING_FAILED, DELIVERED, RETURNING_TO_SENDER, RETURNED_TO_SENDER, CANCELLED -> false;
        };
    }

    /**
     * Tells whether a courier assigned to the stop may see its address in this status. The sender's address is
     * needed for the pickup and for the return, the receiver's address until the delivery is over.
     *
     * @param stop address the courier has to visit
     * @return {@code true} if the address is visible to the courier
     */
    public boolean exposesStop(StopAddress stop) {
        return switch (this) {
            case CREATED -> true;
            case PICKED_UP, IN_HUB, IN_TRANSIT, OUT_FOR_DELIVERY, DELIVERY_FAILED -> stop == StopAddress.RECEIVER;
            case RETURNING_TO_SENDER -> stop == StopAddress.SENDER;
            case ROUTING_FAILED, DELIVERED, RETURNED_TO_SENDER, CANCELLED -> false;
        };
    }

    public static Set<ShipmentStatus> slaTrackedStatuses() {
        Set<ShipmentStatus> tracked = EnumSet.noneOf(ShipmentStatus.class);
        for (ShipmentStatus status : values()) {
            if (status.isSlaTracked()) {
                tracked.add(status);
            }
        }
        return tracked;
    }

    private Set<ShipmentStatus> allowedTargets() {
        return switch (this) {
            case CREATED -> EnumSet.of(PICKED_UP, CANCELLED, ROUTING_FAILED);
            case ROUTING_FAILED -> EnumSet.of(CANCELLED);
            case PICKED_UP -> EnumSet.of(IN_HUB);
            case IN_HUB -> EnumSet.of(IN_TRANSIT, OUT_FOR_DELIVERY);
            case IN_TRANSIT -> EnumSet.of(IN_TRANSIT, IN_HUB, OUT_FOR_DELIVERY);
            case OUT_FOR_DELIVERY -> EnumSet.of(DELIVERED, DELIVERY_FAILED, RETURNING_TO_SENDER);
            case DELIVERY_FAILED -> EnumSet.of(OUT_FOR_DELIVERY, RETURNING_TO_SENDER);
            case RETURNING_TO_SENDER -> EnumSet.of(RETURNED_TO_SENDER);
            case DELIVERED, RETURNED_TO_SENDER, CANCELLED -> EnumSet.noneOf(ShipmentStatus.class);
        };
    }
}
