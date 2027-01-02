package pl.wolfship.operations.application;

import pl.wolfship.common.time.BusinessCalendar;
import pl.wolfship.operations.api.dto.ManualDeliveryRequest;
import pl.wolfship.operations.api.dto.TaskResponse;
import pl.wolfship.operations.api.dto.ScanRequest;
import pl.wolfship.operations.api.mapper.OperationsMapper;
import pl.wolfship.events.RouteDirection;
import pl.wolfship.events.ShipmentScannedEvent;
import pl.wolfship.operations.domain.exception.InvalidDeliveryCodeException;
import pl.wolfship.operations.domain.exception.ManualDeliveryNotAllowedException;
import pl.wolfship.operations.domain.exception.TaskNotCompletedException;
import pl.wolfship.operations.domain.exception.TaskNotDueYetException;
import pl.wolfship.operations.domain.exception.TaskNotFoundException;
import pl.wolfship.operations.domain.exception.UnauthorizedScanException;
import pl.wolfship.operations.domain.model.CancelledShipment;
import pl.wolfship.operations.domain.model.Courier;
import pl.wolfship.operations.domain.model.Task;
import pl.wolfship.events.TaskCompletionStatus;
import pl.wolfship.operations.domain.model.TaskStatus;
import pl.wolfship.operations.domain.model.TaskType;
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
    private final DeliveryCodeService deliveryCodeService;
    private final OperationsMapper operationsMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final CancelledShipmentRepository cancelledShipmentRepository;
    private final BusinessCalendar calendar;
    private final Clock clock;

    /**
     * Completes the next pending task of a shipment and publishes {@link ShipmentScannedEvent} with the stage
     * the shipment reached. Tasks must be completed in sequence, only by the courier they are assigned to,
     * and not before the day they are scheduled for.
     *
     * <p>A hub pickup issues a one-time code for the recipient, and a delivery is completed only with that code.
     * A wrong code does not roll back the transaction, so the attempt is counted.
     *
     * @param request  scanned tracking number and, for a delivery, the code given by the recipient
     * @param userId   identifier of the authenticated courier user
     * @throws pl.wolfship.operations.domain.exception.CourierNotFoundException if the user has no courier profile
     * @throws TaskNotFoundException if the shipment has no pending task
     * @throws TaskNotCompletedException if the previous task in the sequence is still open
     * @throws UnauthorizedScanException if the task is not assigned to this courier
     * @throws TaskNotDueYetException if the task is scheduled for a later day
     * @throws InvalidDeliveryCodeException if the delivery code is missing, wrong or expired
     * @throws pl.wolfship.operations.domain.exception.DeliveryCodeLockedException if there were too many wrong codes
     */
    @Transactional(noRollbackFor = InvalidDeliveryCodeException.class)
    public void scanShipment(ScanRequest request, UUID userId) {
        log.info("Courier scanning shipment: {}", request.trackingNumber());

        Courier courier = courierService.getCourierByUserId(userId);

        Task task = taskRepository
                .findFirstByTrackingNumberAndTaskStatusOrderBySequenceOrder(request.trackingNumber(), TaskStatus.PENDING)
                .orElseThrow(() -> new TaskNotFoundException("No pending task found for shipment: "
                        + request.trackingNumber()));

        validatePreviousTaskClosed(task, request.trackingNumber());

        if (!task.isAssignedTo(courier)) {
            log.warn("Courier {} tried to scan shipment {} but is not authorized", courier.getId(), request.trackingNumber());
            throw new UnauthorizedScanException(request.trackingNumber());
        }

        if (task.isScheduledAfter(calendar.today())) {
            throw new TaskNotDueYetException(request.trackingNumber(), task.getScheduledFor());
        }

        if (task.getTaskType() == TaskType.DELIVERY) {
            deliveryCodeService.verify(task, request.deliveryCode());
        }

        task.complete();
        taskRepository.save(task);

        publishScanned(task, false);

        if (task.getTaskType() == TaskType.HUB_PICKUP) {
            deliveryCodeService.issueAfterHubPickup(task);
        }

        log.info("Shipment {} scanned successfully.", request.trackingNumber());
    }

    /**
     * Completes a delivery on behalf of an administrator when the recipient cannot provide the code. The active code
     * stops working, the administrator and the reason are kept on the task, and the same
     * {@link ShipmentScannedEvent} as after a scan is published.
     *
     * @param taskId  identifier of the delivery task
     * @param request reason of the manual confirmation
     * @param adminId identifier of the authenticated administrator
     * @throws TaskNotFoundException if the task does not exist
     * @throws ManualDeliveryNotAllowedException if the task is not a pending delivery with a courier,
     *                                           or the shipment has not been picked up from the hub yet
     */
    @Transactional
    public void confirmDelivery(UUID taskId, ManualDeliveryRequest request, UUID adminId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new TaskNotFoundException("Task not found: " + taskId));
        taskRepository.lockShipment(task.getShipmentId());

        if (!isOutForDelivery(task)) {
            throw new ManualDeliveryNotAllowedException(taskId);
        }

        deliveryCodeService.revokeActive(task);
        task.confirmManually(adminId, request.reason());
        publishScanned(task, true);

        log.info("Delivery task {} confirmed manually by administrator {}", taskId, adminId);
    }

    /**
     * Returns the open tasks assigned to the authenticated courier, without tasks scheduled for a later day.
     *
     * @param userId identifier of the authenticated courier user
     * @return open tasks of the courier
     * @throws pl.wolfship.operations.domain.exception.CourierNotFoundException if the user has no courier profile
     */
    @Transactional(readOnly = true)
    public List<TaskResponse> getMyCourierTasks(UUID userId) {
        log.info("Getting tasks for courier with userId: {}", userId);

        Courier courier = courierService.getCourierByUserId(userId);

        return taskRepository.findActiveByCourierId(courier.getId(), calendar.today())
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
     * Takes the shipment lock first, so planning that runs at the same time cannot leave tasks behind.
     *
     * @param shipmentId identifier of the cancelled shipment
     */
    @Transactional
    public void cancelShipmentOperations(UUID shipmentId) {
        taskRepository.lockShipment(shipmentId);

        cancelledShipmentRepository.save(new CancelledShipment(shipmentId, Instant.now(clock)));

        List<Task> pendingTasks = taskRepository.findAllByShipmentIdAndTaskStatus(shipmentId, TaskStatus.PENDING);
        for (Task task : pendingTasks) {
            task.cancel();
        }

        log.info("Shipment {} recorded as cancelled, {} pending tasks cancelled", shipmentId, pendingTasks.size());
    }

    private boolean isOutForDelivery(Task task) {
        return task.getTaskType() == TaskType.DELIVERY
                && task.getTaskStatus() == TaskStatus.PENDING
                && task.getCourier() != null
                && taskRepository.findByShipmentIdAndSequenceOrder(task.getShipmentId(), task.getSequenceOrder() - 1)
                        .filter(hubPickup -> hubPickup.getTaskStatus() == TaskStatus.COMPLETED)
                        .isPresent();
    }

    private void publishScanned(Task task, boolean manuallyConfirmed) {
        eventPublisher.publishEvent(new ShipmentScannedEvent(
                UUID.randomUUID(),
                Instant.now(clock),
                task.getShipmentId(),
                task.getTrackingNumber(),
                task.getDirection(),
                resolveCompletionStatus(task),
                task.getSequenceOrder(),
                task.getCourier().getId(),
                resolveHubId(task),
                resolveLocation(task),
                task.getRecipientEmail(),
                manuallyConfirmed
        ));
    }

    private TaskCompletionStatus resolveCompletionStatus(Task task) {
        return switch (task.getTaskType()) {
            case PICKUP -> TaskCompletionStatus.PICKED_UP;
            case HUB_DROPOFF -> TaskCompletionStatus.IN_HUB;
            case LINE_HAUL -> TaskCompletionStatus.IN_TRANSIT;
            case HUB_PICKUP -> TaskCompletionStatus.OUT_FOR_DELIVERY;
            case DELIVERY -> task.getDirection() == RouteDirection.RETURN
                    ? TaskCompletionStatus.RETURNED_TO_SENDER
                    : TaskCompletionStatus.DELIVERED;
        };
    }

    private UUID resolveHubId(Task task) {
        return switch (task.getTaskType()) {
            case HUB_DROPOFF, LINE_HAUL -> task.getTargetHubId();
            case HUB_PICKUP -> task.getSourceHubId();
            case PICKUP, DELIVERY -> null;
        };
    }

    private String resolveLocation(Task task) {
        return switch (task.getTaskType()) {
            case PICKUP -> "Strefa nadawcy";
            case HUB_DROPOFF -> "Hub " + task.getTargetHubId();
            case HUB_PICKUP -> "Hub " + task.getSourceHubId();
            case LINE_HAUL -> "Trasa " + task.getSourceHubId() + " → " + task.getTargetHubId();
            case DELIVERY -> task.getDirection() == RouteDirection.RETURN ? "Strefa nadawcy" : "Strefa odbiorcy";
        };
    }

    private void validatePreviousTaskClosed(Task currentTask, String trackingNumber) {
        if (currentTask.getSequenceOrder() == 1) {
            return;
        }

        Task previousTask = taskRepository
                .findByShipmentIdAndSequenceOrder(currentTask.getShipmentId(),
                        currentTask.getSequenceOrder() - 1)
                .orElseThrow(() -> new TaskNotFoundException("Previous task not found for shipment: " + trackingNumber));

        if (previousTask.getTaskStatus() == TaskStatus.PENDING) {
            log.warn("Cannot scan shipment {} — previous task {} is still {}", trackingNumber, previousTask.getTaskType(),
                    previousTask.getTaskStatus());

            throw new TaskNotCompletedException(trackingNumber, previousTask.getTaskType().name());
        }
    }
}