package pl.wolfship.operations.application;

import pl.wolfship.operations.api.dto.AssignCourierRequest;
import pl.wolfship.operations.api.dto.CourierResponse;
import pl.wolfship.operations.api.mapper.OperationsMapper;
import pl.wolfship.operations.domain.exception.CourierAlreadyExistsException;
import pl.wolfship.operations.domain.exception.CourierNotFoundException;
import pl.wolfship.operations.domain.exception.InvalidCourierAssignmentException;
import pl.wolfship.operations.domain.model.*;
import pl.wolfship.operations.domain.repository.CancelledShipmentRepository;
import pl.wolfship.operations.domain.repository.CourierRepository;
import pl.wolfship.operations.domain.repository.TaskRepository;
import pl.wolfship.events.RouteCalculatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Manages courier profiles and plans courier tasks for routed shipments.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CourierService {

    private final CourierRepository courierRepository;
    private final TaskRepository taskRepository;
    private final OperationsMapper operationsMapper;
    private final CancelledShipmentRepository cancelledShipmentRepository;

    /**
     * Creates the ordered chain of courier tasks for a routed shipment: pickup and hub drop-off by the source zone
     * courier, one line-haul task per pair of consecutive hubs, then hub pickup and delivery by the target zone
     * courier. Zone couriers are chosen by the lowest number of open tasks. When no active courier is available,
     * the task is created without a courier and appears among unassigned tasks. Shipments cancelled before
     * routing finished are skipped. Skipped as well when the shipment already has tasks, because the event can be
     * delivered more than once.
     *
     * @param event the calculated route of the shipment
     */
    @Transactional
    public void createTasksForRoute(RouteCalculatedEvent event) {
        log.info("Creating tasks for shipment: {}", event.trackingNumber());

        if (cancelledShipmentRepository.existsById(event.shipmentId())) {
            log.info("Shipment {} was cancelled before routing finished, skipping task creation", event.trackingNumber());
            return;
        }

        if (taskRepository.existsByShipmentId(event.shipmentId())) {
            log.debug("Tasks for shipment {} already exist, skipping repeated event", event.trackingNumber());
            return;
        }

        List<Task> tasks = new ArrayList<>();
        int sequence = 1;

        Courier zoneCourierSource = findZoneCourier(event.sourceZoneId());

        tasks.add(Task.builder()
                .shipmentId(event.shipmentId())
                .trackingNumber(event.trackingNumber())
                .courier(zoneCourierSource)
                .taskType(TaskType.PICKUP)
                .taskStatus(TaskStatus.PENDING)
                .receiverEmail(event.recipientEmail())
                .sequenceOrder(sequence++)
                .build());

        tasks.add(Task.builder()
                .shipmentId(event.shipmentId())
                .trackingNumber(event.trackingNumber())
                .courier(zoneCourierSource)
                .taskType(TaskType.HUB_DROPOFF)
                .taskStatus(TaskStatus.PENDING)
                .targetHubId(event.sourceHubId())
                .receiverEmail(event.recipientEmail())
                .sequenceOrder(sequence++)
                .build());

        List<UUID> hubs = event.hubSequence();
        for (int i = 0; i < hubs.size() - 1; i++) {
            UUID sourceHub = hubs.get(i);
            UUID targetHub = hubs.get(i + 1);

            Courier lineHaulCourier = findLineHaulCourier(sourceHub, targetHub);

            tasks.add(Task.builder()
                    .shipmentId(event.shipmentId())
                    .trackingNumber(event.trackingNumber())
                    .courier(lineHaulCourier)
                    .taskType(TaskType.LINE_HAUL)
                    .taskStatus(TaskStatus.PENDING)
                    .sourceHubId(sourceHub)
                    .targetHubId(targetHub)
                    .receiverEmail(event.recipientEmail())
                    .sequenceOrder(sequence++)
                    .build());
        }

        Courier zoneCourierTarget = findZoneCourier(event.targetZoneId());

        tasks.add(Task.builder()
                .shipmentId(event.shipmentId())
                .trackingNumber(event.trackingNumber())
                .courier(zoneCourierTarget)
                .taskType(TaskType.HUB_PICKUP)
                .taskStatus(TaskStatus.PENDING)
                .sourceHubId(event.targetHubId())
                .receiverEmail(event.recipientEmail())
                .sequenceOrder(sequence++)
                .build());

        tasks.add(Task.builder()
                .shipmentId(event.shipmentId())
                .trackingNumber(event.trackingNumber())
                .courier(zoneCourierTarget)
                .taskType(TaskType.DELIVERY)
                .taskStatus(TaskStatus.PENDING)
                .receiverEmail(event.recipientEmail())
                .sequenceOrder(sequence)
                .build());

        taskRepository.saveAll(tasks);
        log.info("Created {} tasks for shipment: {}", tasks.size(), event.trackingNumber());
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
        Courier courier = courierRepository.findById(courierId)
                .orElseThrow(() -> new CourierNotFoundException("Courier not found: " + courierId));
        return operationsMapper.toCourierResponse(courier);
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
        return courierRepository.findBySourceHubIdAndTargetHubIdAndActiveTrue(sourceHubId, targetHubId)
                .orElseGet(() -> {
                    log.warn("No active line-haul courier found for route: {} → {}", sourceHubId, targetHubId);
                    return null;
                });
    }
}