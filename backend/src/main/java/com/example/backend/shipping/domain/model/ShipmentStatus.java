package com.example.backend.shipping.domain.model;

import java.util.EnumSet;
import java.util.Set;

public enum ShipmentStatus {
    CREATED,
    ROUTING_FAILED,
    PICKED_UP,
    IN_HUB,
    IN_TRANSIT,
    OUT_FOR_DELIVERY,
    DELIVERED,
    CANCELLED;

    public boolean canTransitionTo(ShipmentStatus target) {
        return allowedTargets().contains(target);
    }

    private Set<ShipmentStatus> allowedTargets() {
        return switch (this) {
            case CREATED -> EnumSet.of(PICKED_UP, CANCELLED, ROUTING_FAILED);
            case ROUTING_FAILED -> EnumSet.of(CANCELLED);
            case PICKED_UP -> EnumSet.of(IN_HUB);
            case IN_HUB -> EnumSet.of(IN_TRANSIT, OUT_FOR_DELIVERY);
            case IN_TRANSIT -> EnumSet.of(IN_TRANSIT, IN_HUB, OUT_FOR_DELIVERY);
            case OUT_FOR_DELIVERY -> EnumSet.of(DELIVERED);
            case DELIVERED, CANCELLED -> EnumSet.noneOf(ShipmentStatus.class);
        };
    }
}
