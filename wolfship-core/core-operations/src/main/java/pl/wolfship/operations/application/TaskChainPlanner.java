package pl.wolfship.operations.application;

import org.springframework.stereotype.Component;
import pl.wolfship.events.RouteCalculatedEvent;
import pl.wolfship.events.RouteDirection;
import pl.wolfship.operations.domain.model.Courier;
import pl.wolfship.operations.domain.model.Task;
import pl.wolfship.operations.domain.model.TaskType;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Component
public class TaskChainPlanner {

    /**
     * Plans the ordered chain of courier tasks for a route: pickup and hub drop-off by the source zone courier,
     * one line-haul task per pair of consecutive hubs, then hub pickup and delivery by the target zone courier.
     * A return has no pickup, because the courier already has the shipment after the failed delivery.
     *
     * @param route         the calculated route of the shipment
     * @param firstSequence position of the first planned task in the shipment's task chain
     * @param couriers      couriers chosen for the route
     * @return tasks in the order they have to be completed, not stored yet
     */
    public List<Task> plan(RouteCalculatedEvent route, int firstSequence, CourierAssignment couriers) {
        List<Task> tasks = new ArrayList<>();
        int sequence = firstSequence;

        if (route.direction() == RouteDirection.OUTBOUND) {
            tasks.add(task(route, TaskType.PICKUP, couriers.sourceZoneCourier(), sequence++)
                    .zoneId(route.sourceZoneId())
                    .build());
        }
        tasks.add(task(route, TaskType.HUB_DROPOFF, couriers.sourceZoneCourier(), sequence++)
                .zoneId(route.sourceZoneId())
                .targetHubId(route.sourceHubId())
                .build());

        for (LineHaulLeg leg : couriers.lineHaulLegs()) {
            tasks.add(task(route, TaskType.LINE_HAUL, leg.courier(), sequence++)
                    .sourceHubId(leg.sourceHubId())
                    .targetHubId(leg.targetHubId())
                    .build());
        }

        tasks.add(task(route, TaskType.HUB_PICKUP, couriers.targetZoneCourier(), sequence++)
                .zoneId(route.targetZoneId())
                .sourceHubId(route.targetHubId())
                .build());
        tasks.add(task(route, TaskType.DELIVERY, couriers.targetZoneCourier(), sequence)
                .zoneId(route.targetZoneId())
                .build());

        return tasks;
    }

    /**
     * Plans another delivery attempt: the same courier picks the shipment up from the same hub and delivers it again.
     * Delivery is always the last task of a chain, so the new tasks continue its numbering.
     *
     * @param hubPickup       hub pickup task that preceded the failed delivery
     * @param failedDelivery  delivery task that failed
     * @param nextAttemptDate day of the next attempt
     * @return hub pickup and delivery tasks, not stored yet
     */
    public List<Task> planRetry(Task hubPickup, Task failedDelivery, LocalDate nextAttemptDate) {
        int sequence = failedDelivery.getSequenceOrder() + 1;
        return List.of(
                retryTask(failedDelivery, TaskType.HUB_PICKUP, nextAttemptDate, sequence)
                        .sourceHubId(hubPickup.getSourceHubId())
                        .build(),
                retryTask(failedDelivery, TaskType.DELIVERY, nextAttemptDate, sequence + 1).build());
    }

    private Task.TaskBuilder retryTask(Task failedDelivery, TaskType type, LocalDate nextAttemptDate, int sequence) {
        return Task.builder()
                .shipmentId(failedDelivery.getShipmentId())
                .trackingNumber(failedDelivery.getTrackingNumber())
                .courier(failedDelivery.getCourier())
                .taskType(type)
                .direction(failedDelivery.getDirection())
                .zoneId(failedDelivery.getZoneId())
                .scheduledFor(nextAttemptDate)
                .recipientEmail(failedDelivery.getRecipientEmail())
                .sequenceOrder(sequence);
    }

    private Task.TaskBuilder task(RouteCalculatedEvent route, TaskType type, Courier courier, int sequence) {
        return Task.builder()
                .shipmentId(route.shipmentId())
                .trackingNumber(route.trackingNumber())
                .courier(courier)
                .taskType(type)
                .direction(route.direction())
                .recipientEmail(route.recipientEmail())
                .sequenceOrder(sequence);
    }
}
