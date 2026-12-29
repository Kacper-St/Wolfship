package pl.wolfship.operations.application;

import pl.wolfship.operations.domain.model.Courier;

import java.util.List;

/**
 * Couriers chosen for the tasks of one route. A courier is {@code null} when none is available,
 * and the task is then planned without a courier.
 *
 * @param sourceZoneCourier courier who brings the shipment to the first hub
 * @param lineHaulLegs      consecutive hub connections with their couriers, in route order
 * @param targetZoneCourier courier who delivers the shipment from the last hub
 */
public record CourierAssignment(
        Courier sourceZoneCourier,
        List<LineHaulLeg> lineHaulLegs,
        Courier targetZoneCourier
) {}
