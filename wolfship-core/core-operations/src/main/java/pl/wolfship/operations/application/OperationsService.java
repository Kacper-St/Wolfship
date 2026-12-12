package pl.wolfship.operations.application;

import pl.wolfship.operations.api.dto.TaskResponse;
import pl.wolfship.operations.api.dto.ScanRequest;
import pl.wolfship.operations.api.mapper.OperationsMapper;
import pl.wolfship.events.ShipmentScannedEvent;
import pl.wolfship.operations.domain.exception.TaskNotCompletedException;
import pl.wolfship.operations.domain.exception.TaskNotFoundException;
import pl.wolfship.operations.domain.exception.UnauthorizedScanException;
import pl.wolfship.operations.domain.model.CancelledShipment;
import pl.wolfship.operations.domain.model.Courier;
import pl.wolfship.operations.domain.model.Task;
import pl.wolfship.events.TaskCompletionStatus;
import pl.wolfship.operations.domain.model.TaskStatus;
import pl.wolfship.operations.domain.repository.CancelledShipmentRepository;
import pl.wolfship.operations.domain.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Executes courier work on shipments: scanning, listing tasks and cancelling operations of a shipment.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OperationsService {

    private final TaskRepository taskRepository;
    private final CourierService courierService;
    private final OperationsMapper operationsMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final CancelledShipmentRepository cancelledShipmentRepository;
    private final Clock clock;

    /**
     * Completes the next pending task of a shipment and publishes {@link ShipmentScannedEvent} with the stage
     * the shipment reached. Tasks must be completed in sequence, and only by the courier they are assigned to.
     *
     * @param request  scanned tracking number
     * @param userId   identifier of the authenticated courier user
     * @throws pl.wolfship.operations.domain.exception.CourierNotFoundException if the user has no courier profile
     * @throws TaskNotFoundException if the shipment has no pending task
     * @throws TaskNotCompletedException if the previous task in the sequence is not completed yet
     * @throws UnauthorizedScanException if the task is not assigned to this courier
     */
    @Transactional
    public void scanShipment(ScanRequest request, UUID userId) {
        log.info("Courier scanning shipment: {}", request.trackingNumber());

        Courier courier = courierService.getCourierByUserId(userId);

        Task task = taskRepository
                .findFirstByTrackingNumberAndTaskStatusOrderBySequenceOrder(request.trackingNumber(), TaskStatus.PENDING)
                .orElseThrow(() -> new TaskNotFoundException("No pending task found for shipment: "
                        + request.trackingNumber()));

        validatePreviousTaskCompleted(task, request.trackingNumber());

        if (task.getCourier() == null || !task.getCourier().getId().equals(courier.getId())) {
            log.warn("Courier {} tried to scan shipment {} but is not authorized", courier.getId(), request.trackingNumber());
            throw new UnauthorizedScanException(request.trackingNumber());
        }

        task.setTaskStatus(TaskStatus.COMPLETED);
        taskRepository.save(task);

        TaskCompletionStatus completionStatus = resolveCompletionStatus(task);

        eventPublisher.publishEvent(new ShipmentScannedEvent(
                UUID.randomUUID(),
                Instant.now(clock),
                task.getShipmentId(),
                task.getTrackingNumber(),
                completionStatus,
                task.getSequenceOrder(),
                courier.getId(),
                resolveLocation(task),
                resolveDescription(task, completionStatus),
                task.getReceiverEmail()
        ));

        log.info("Shipment {} scanned successfully.", request.trackingNumber());
    }

    /**
     * Returns the open tasks assigned to the authenticated courier.
     *
     * @param userId identifier of the authenticated courier user
     * @return open tasks of the courier
     * @throws pl.wolfship.operations.domain.exception.CourierNotFoundException if the user has no courier profile
     */
    @Transactional(readOnly = true)
    public List<TaskResponse> getMyCourierTasks(UUID userId) {
        log.info("Getting tasks for courier with userId: {}", userId);

        Courier courier = courierService.getCourierByUserId(userId);

        return taskRepository.findActiveByCourierId(courier.getId())
                .stream()
                .map(operationsMapper::toTaskResponse)
                .toList();
    }

    /**
     * Returns pending tasks created without a courier, because none was available when the route was planned.
     *
     * @return pending tasks with no courier
     */
    @Transactional(readOnly = true)
    public List<TaskResponse> getUnassignedTasks() {
        log.info("Getting unassigned tasks");

        return taskRepository.findAllByCourierIsNullAndTaskStatus(TaskStatus.PENDING)
                .stream()
                .map(operationsMapper::toTaskResponse)
                .toList();
    }

    /**
     * Records the shipment as cancelled and cancels its pending tasks. The record is kept because cancellation
     * can arrive before the tasks exist; {@link CourierService#createTasksForRoute} checks it and skips planning.
     *
     * @param shipmentId identifier of the cancelled shipment
     */
    @Transactional
    public void cancelShipmentOperations(UUID shipmentId) {
        cancelledShipmentRepository.save(new CancelledShipment(shipmentId, Instant.now(clock)));

        List<Task> pendingTasks = taskRepository.findAllByShipmentIdAndTaskStatus(shipmentId, TaskStatus.PENDING);
        for (Task task : pendingTasks) {
            task.setTaskStatus(TaskStatus.CANCELLED);
        }

        log.info("Shipment {} recorded as cancelled, {} pending tasks cancelled", shipmentId, pendingTasks.size());
    }

    private TaskCompletionStatus resolveCompletionStatus(Task task) {
        return switch (task.getTaskType()) {
            case PICKUP -> TaskCompletionStatus.PICKED_UP;
            case HUB_DROPOFF -> TaskCompletionStatus.IN_HUB;
            case LINE_HAUL -> TaskCompletionStatus.IN_TRANSIT;
            case HUB_PICKUP -> TaskCompletionStatus.OUT_FOR_DELIVERY;
            case DELIVERY -> TaskCompletionStatus.DELIVERED;
        };
    }

    private String resolveLocation(Task task) {
        return switch (task.getTaskType()) {
            case PICKUP -> "Strefa nadawcy";
            case HUB_DROPOFF -> "Hub " + task.getTargetHubId();
            case HUB_PICKUP -> "Hub " + task.getSourceHubId();
            case LINE_HAUL -> "Trasa " + task.getSourceHubId() + " → " + task.getTargetHubId();
            case DELIVERY -> "Strefa odbiorcy";
        };
    }

    private String resolveDescription(Task task, TaskCompletionStatus status) {
        return switch (status) {
            case PICKED_UP -> "Paczka odebrana przez kuriera";
            case IN_HUB -> "Paczka w centrum logistycznym";
            case IN_TRANSIT -> "Paczka w transporcie między hubami";
            case OUT_FOR_DELIVERY -> "Kurier jedzie do odbiorcy";
            case DELIVERED -> "Paczka doręczona";
        };
    }

    private void validatePreviousTaskCompleted(Task currentTask, String trackingNumber) {
        if (currentTask.getSequenceOrder() == 1) {
            return;
        }

        Task previousTask = taskRepository
                .findByShipmentIdAndSequenceOrder(currentTask.getShipmentId(),
                        currentTask.getSequenceOrder() - 1)
                .orElseThrow(() -> new TaskNotFoundException("Previous task not found for shipment: " + trackingNumber));

        if (previousTask.getTaskStatus() != TaskStatus.COMPLETED) {
            log.warn("Cannot scan shipment {} — previous task {} is still {}", trackingNumber, previousTask.getTaskType(),
                    previousTask.getTaskStatus());

            throw new TaskNotCompletedException(trackingNumber, previousTask.getTaskType().name());
        }
    }
}