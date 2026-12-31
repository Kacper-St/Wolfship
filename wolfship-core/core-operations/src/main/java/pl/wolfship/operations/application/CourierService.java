package pl.wolfship.operations.application;

import pl.wolfship.operations.api.dto.AssignCourierRequest;
import pl.wolfship.operations.api.dto.CourierResponse;
import pl.wolfship.operations.api.dto.TaskResponse;
import pl.wolfship.operations.api.mapper.OperationsMapper;
import pl.wolfship.operations.domain.exception.CourierAlreadyExistsException;
import pl.wolfship.operations.domain.exception.CourierNotEligibleForTaskException;
import pl.wolfship.operations.domain.exception.CourierNotFoundException;
import pl.wolfship.operations.domain.exception.InvalidCourierAssignmentException;
import pl.wolfship.operations.domain.exception.TaskNotFoundException;
import pl.wolfship.operations.domain.exception.TaskNotPendingException;
import pl.wolfship.operations.domain.model.*;
import pl.wolfship.operations.domain.repository.CancelledShipmentRepository;
import pl.wolfship.operations.domain.repository.CourierRepository;
import pl.wolfship.operations.domain.repository.TaskRepository;
import pl.wolfship.events.CourierAssignmentsChangedEvent;
import pl.wolfship.events.CourierStop;
import pl.wolfship.events.RouteCalculatedEvent;
import pl.wolfship.events.RouteDirection;
import pl.wolfship.events.StopAddress;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Manages courier profiles, plans courier tasks for routed shipments and assigns couriers to them.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CourierService {

    private static final int FIRST_SEQUENCE = 1;

    private final CourierRepository courierRepository;
    private final TaskRepository taskRepository;
    private final TaskChainPlanner taskChainPlanner;
    private final OperationsMapper operationsMapper;
    private final CancelledShipmentRepository cancelledShipmentRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    /**
     * Creates the chain of courier tasks for a routed shipment, in the shape planned by {@link TaskChainPlanner}.
     * Couriers are chosen by the lowest number of open tasks. When no active courier is available,
     * the task is created without a courier and appears among unassigned tasks. Shipments cancelled before
     * routing finished are skipped. Skipped as well when the shipment already has tasks in this direction, because
     * the event can be delivered more than once.
     *
     * <p>A return continues the numbering of the existing tasks and starts with the courier of the last one,
     * who still has the shipment after the failed delivery.
     *
     * <p>Takes the shipment lock first, so a cancellation running at the same time is either seen here
     * or sees the tasks created here.
     *
     * <p>Publishes {@link CourierAssignmentsChangedEvent} with the stops of the chosen couriers.
     *
     * @param event the calculated route of the shipment
     */
    @Transactional
    public void createTasksForRoute(RouteCalculatedEvent event) {
        log.info("Creating tasks for shipment: {}", event.trackingNumber());

        taskRepository.lockShipment(event.shipmentId());

        if (cancelledShipmentRepository.existsById(event.shipmentId())) {
            log.info("Shipment {} was cancelled before routing finished, skipping task creation", event.trackingNumber());
            return;
        }

        if (taskRepository.existsByShipmentIdAndDirection(event.shipmentId(), event.direction())) {
            log.debug("{} tasks for shipment {} already exist, skipping repeated event",
                    event.direction(), event.trackingNumber());
            return;
        }

        Optional<Task> lastTask = taskRepository.findFirstByShipmentIdOrderBySequenceOrderDesc(event.shipmentId());
        int firstSequence = lastTask.map(task -> task.getSequenceOrder() + 1).orElse(FIRST_SEQUENCE);
        Courier sourceZoneCourier = lastTask.map(Task::getCourier)
                .orElseGet(() -> findZoneCourier(event.sourceZoneId()));

        List<Task> tasks = taskChainPlanner.plan(event, firstSequence, findCouriers(event, sourceZoneCourier));

        taskRepository.saveAll(tasks);
        publishCourierStops(event.shipmentId());
        log.info("Created {} tasks for shipment: {}", tasks.size(), event.trackingNumber());
    }

    /**
     * Assigns a courier to a pending task, either because none was available when the route was planned
     * or to replace the current one. Only this task changes, other tasks of the shipment keep their couriers.
     * Takes the shipment lock, so changes to the tasks of one shipment run one after another, and publishes
     * {@link CourierAssignmentsChangedEvent}, which takes access to the address away from the replaced courier.
     *
     * @param taskId    identifier of the task
     * @param courierId identifier of the courier profile
     * @return the task with its new courier
     * @throws TaskNotFoundException if the task does not exist
     * @throws TaskNotPendingException if the task is already closed
     * @throws CourierNotFoundException if no courier has this identifier
     * @throws CourierNotEligibleForTaskException if the courier is inactive or serves another zone or hub connection
     */
    @Transactional
    public TaskResponse assignCourierToTask(UUID taskId, UUID courierId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new TaskNotFoundException("Task not found: " + taskId));
        taskRepository.lockShipment(task.getShipmentId());

        if (task.getTaskStatus() != TaskStatus.PENDING) {
            throw new TaskNotPendingException(taskId);
        }

        Courier courier = findCourier(courierId);
        if (!courier.canPerform(task)) {
            throw new CourierNotEligibleForTaskException(courierId, taskId);
        }

        task.assignCourier(courier);
        publishCourierStops(task.getShipmentId());
        log.info("Courier {} assigned to task {}", courierId, taskId);

        return operationsMapper.toTaskResponse(task);
    }

    /**
     * Creates an active courier profile for an existing user. A zone courier needs a zone,
     * a line-haul courier needs the source and target hubs of the connection it serves.
     *
     * @param request courier type and its zone or hub connection
     * @return the created courier profile
     * @throws InvalidCourierAssignmentException if the zone or hubs required by the courier type are missing
     * @throws CourierAlreadyExistsException if the user already has a courier profile
     */
    @Transactional
    public CourierResponse assignCourier(AssignCourierRequest request) {
        log.info("Assigning courier profile for userId: {}", request.userId());

        if (request.courierType() == CourierType.ZONE_COURIER && request.zoneId() == null) {
            throw new InvalidCourierAssignmentException("zoneId is required for ZONE_COURIER");
        }

        if (request.courierType() == CourierType.LINE_HAUL_COURIER && (request.sourceHubId() == null || request.targetHubId() == null)) {
            throw new InvalidCourierAssignmentException("sourceHubId and targetHubId are required for LINE_HAUL_COURIER");
        }

        if (courierRepository.existsByUserId(request.userId())) {
            throw new CourierAlreadyExistsException("Courier profile already exists for user: " + request.userId());
        }

        Courier courier = Courier.builder()
                .userId(request.userId())
                .courierType(request.courierType())
                .zoneId(request.zoneId())
                .sourceHubId(request.sourceHubId())
                .targetHubId(request.targetHubId())
                .active(true)
                .build();

        Courier saved = courierRepository.save(courier);
        log.info("Courier profile created for userId: {}", request.userId());

        return operationsMapper.toCourierResponse(saved);
    }

    /**
     * Returns the courier profile of a user.
     *
     * @param userId identifier of the user in the identity provider
     * @return the courier profile
     * @throws CourierNotFoundException if the user has no courier profile
     */
    @Transactional(readOnly = true)
    public Courier getCourierByUserId(UUID userId) {
        return courierRepository.findByUserId(userId)
                .orElseThrow(() -> new CourierNotFoundException("Courier not found for user: " + userId));
    }

    /**
     * Returns a courier profile by its identifier.
     *
     * @param courierId identifier of the courier profile
     * @return the courier profile
     * @throws CourierNotFoundException if no courier has this identifier
     */
    @Transactional(readOnly = true)
    public CourierResponse getCourierById(UUID courierId) {
        return operationsMapper.toCourierResponse(findCourier(courierId));
    }

    private Courier findCourier(UUID courierId) {
        return courierRepository.findById(courierId)
                .orElseThrow(() -> new CourierNotFoundException("Courier not found: " + courierId));
    }

    private void publishCourierStops(UUID shipmentId) {
        List<CourierStop> stops = taskRepository.findStopTasksByShipmentId(shipmentId).stream()
                .map(task -> new CourierStop(task.getCourier().getUserId(), resolveStopAddress(task)))
                .distinct()
                .toList();
        if (stops.isEmpty()) {
            return;
        }
        eventPublisher.publishEvent(new CourierAssignmentsChangedEvent(
                UUID.randomUUID(), Instant.now(clock), shipmentId, stops));
    }

    private StopAddress resolveStopAddress(Task task) {
        boolean visitsReceiver = task.getTaskType() == TaskType.DELIVERY
                && task.getDirection() == RouteDirection.OUTBOUND;
        return visitsReceiver ? StopAddress.RECEIVER : StopAddress.SENDER;
    }

    private CourierAssignment findCouriers(RouteCalculatedEvent route, Courier sourceZoneCourier) {
        List<UUID> hubs = route.hubSequence();
        List<LineHaulLeg> lineHaulLegs = new ArrayList<>();
        for (int i = 0; i < hubs.size() - 1; i++) {
            UUID sourceHubId = hubs.get(i);
            UUID targetHubId = hubs.get(i + 1);
            lineHaulLegs.add(new LineHaulLeg(sourceHubId, targetHubId, findLineHaulCourier(sourceHubId, targetHubId)));
        }
        return new CourierAssignment(
                sourceZoneCourier,
                lineHaulLegs,
                findZoneCourier(route.targetZoneId()));
    }

    private Courier findZoneCourier(UUID zoneId) {
        return courierRepository
                .findByZoneIdAndActiveTrueOrderByWorkload(zoneId)
                .stream()
                .findFirst()
                .orElseGet(() -> {
                    log.warn("No active courier found for zone: {}", zoneId);
                    return null;
                });
    }

    private Courier findLineHaulCourier(UUID sourceHubId, UUID targetHubId) {
        return courierRepository
                .findBySourceHubIdAndTargetHubIdAndActiveTrueOrderByWorkload(sourceHubId, targetHubId)
                .stream()
                .findFirst()
                .orElseGet(() -> {
                    log.warn("No active line-haul courier found for route: {} → {}", sourceHubId, targetHubId);
                    return null;
                });
    }
}