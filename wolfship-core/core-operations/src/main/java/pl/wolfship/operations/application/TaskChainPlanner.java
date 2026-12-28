package pl.wolfship.operations.application;

import org.springframework.stereotype.Component;
import pl.wolfship.events.RouteCalculatedEvent;
import pl.wolfship.operations.domain.model.Courier;
import pl.wolfship.operations.domain.model.Task;
import pl.wolfship.operations.domain.model.TaskType;

import java.util.ArrayList;
import java.util.List;

@Component
public class TaskChainPlanner {

    private static final int FIRST_SEQUENCE = 1;

    /**
     * Plans the ordered chain of courier tasks for a route: pickup and hub drop-off by the source zone courier,
     * one line-haul task per pair of consecutive hubs, then hub pickup and delivery by the target zone courier.
     *
     * @param route    the calculated route of the shipment
     * @param couriers couriers chosen for the route
     * @return tasks in the order they have to be completed, not stored yet
     */
    public List<Task> plan(RouteCalculatedEvent route, CourierAssignment couriers) {
        List<Task> tasks = new ArrayList<>();
        int sequence = FIRST_SEQUENCE;

        tasks.add(task(route, TaskType.PICKUP, couriers.sourceZoneCourier(), sequence++).build());
        tasks.add(task(route, TaskType.HUB_DROPOFF, couriers.sourceZoneCourier(), sequence++)
                .targetHubId(route.sourceHubId())
                .build());

        for (LineHaulLeg leg : couriers.lineHaulLegs()) {
            tasks.add(task(route, TaskType.LINE_HAUL, leg.courier(), sequence++)
                    .sourceHubId(leg.sourceHubId())
                    .targetHubId(leg.targetHubId())
                    .build());
        }

        tasks.add(task(route, TaskType.HUB_PICKUP, couriers.targetZoneCourier(), sequence++)
                .sourceHubId(route.targetHubId())
                .build());
        tasks.add(task(route, TaskType.DELIVERY, couriers.targetZoneCourier(), sequence).build());

        return tasks;
    }

    private Task.TaskBuilder task(RouteCalculatedEvent route, TaskType type, Courier courier, int sequence) {
        return Task.builder()
                .shipmentId(route.shipmentId())
                .trackingNumber(route.trackingNumber())
                .courier(courier)
                .taskType(type)
                .receiverEmail(route.recipientEmail())
                .sequenceOrder(sequence);
    }
}
