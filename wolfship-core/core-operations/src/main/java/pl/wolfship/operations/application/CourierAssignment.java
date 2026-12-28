package pl.wolfship.operations.application;

import pl.wolfship.operations.domain.model.Courier;

import java.util.List;

/**
 * Couriers chosen for the tasks of one route. A courier is {@code null} when none is available,
 * and the task is then planned without a courier.
 *
 * @param sourceZoneCourier courier of the zone where the route starts
 * @param lineHaulLegs      consecutive hub connections with their couriers, in route order
 * @param targetZoneCourier courier of the zone where the route ends
 */
public record CourierAssignment(
        Courier sourceZoneCourier,
        List<LineHaulLeg> lineHaulLegs,
        Courier targetZoneCourier
) {}
