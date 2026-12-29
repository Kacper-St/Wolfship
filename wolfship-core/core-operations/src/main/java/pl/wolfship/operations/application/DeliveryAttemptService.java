package pl.wolfship.operations.application;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.wolfship.common.api.SortValidator;
import pl.wolfship.common.time.BusinessCalendar;
import pl.wolfship.events.DeliveryAttemptFailedEvent;
import pl.wolfship.operations.api.dto.DeliveryAttemptResponse;
import pl.wolfship.operations.api.dto.EscalationResponse;
import pl.wolfship.operations.api.dto.FailedAttemptRequest;
import pl.wolfship.operations.api.mapper.OperationsMapper;
import pl.wolfship.operations.domain.exception.FailedAttemptNotAllowedException;
import pl.wolfship.operations.domain.exception.TaskNotCompletedException;
import pl.wolfship.operations.domain.exception.TaskNotFoundException;
import pl.wolfship.operations.domain.exception.UnauthorizedScanException;
import pl.wolfship.operations.domain.model.Courier;
import pl.wolfship.operations.domain.model.DeliveryAttempt;
import pl.wolfship.operations.domain.model.Task;
import pl.wolfship.operations.domain.model.TaskStatus;
import pl.wolfship.operations.domain.model.TaskType;
import pl.wolfship.operations.domain.repository.DeliveryAttemptRepository;
import pl.wolfship.operations.domain.repository.TaskRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

/**
 * Records failed deliveries and decides what happens to the shipment next.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeliveryAttemptService {

    private static final Set<String> SORTABLE_PROPERTIES = Set.of("attemptedAt");

    private final TaskRepository taskRepository;
    private final DeliveryAttemptRepository deliveryAttemptRepository;
    private final CourierService courierService;
    private final DeliveryRetryPolicy retryPolicy;
    private final TaskChainPlanner taskChainPlanner;
    private final OperationsMapper operationsMapper;
    private final SortValidator sortValidator;
    private final BusinessCalendar calendar;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    /**
     * Closes a delivery task as failed and publishes {@link DeliveryAttemptFailedEvent}. When another attempt is
     * allowed, the shipment waits in the hub and new pickup and delivery tasks are planned for the next working day.
     * Otherwise a shipment on its way to the receiver goes back to the sender, and a shipment already being
     * returned needs a decision of an administrator.
     *
     * @param taskId  identifier of the delivery task
     * @param request reason and internal note of the courier
     * @param userId  identifier of the authenticated courier user
     * @return number of the attempt and what happens next
     * @throws pl.wolfship.operations.domain.exception.CourierNotFoundException if the user has no courier profile
     * @throws TaskNotFoundException if the task does not exist
     * @throws UnauthorizedScanException if the task is not assigned to this courier
     * @throws FailedAttemptNotAllowedException if the task is not a pending delivery
     * @throws TaskNotCompletedException if the shipment has not been picked up from the hub yet
     */
    @Transactional
    public DeliveryAttemptResponse reportFailure(UUID taskId, FailedAttemptRequest request, UUID userId) {
        Courier courier = courierService.getCourierByUserId(userId);
        Task delivery = findTask(taskId);
        validateReportable(delivery, courier);
        Task hubPickup = findCompletedHubPickup(delivery);

        int attemptNumber = nextAttemptNumber(delivery);
        FailedDeliveryOutcome outcome = retryPolicy.decide(delivery.getDirection(), request.reason(), attemptNumber);

        DeliveryAttempt attempt = saveAttempt(delivery, request, attemptNumber, outcome);
        delivery.fail();
        LocalDate nextAttemptDate = outcome == FailedDeliveryOutcome.RETRY ? planRetry(hubPickup, delivery) : null;

        publishFailure(delivery, attempt, outcome, nextAttemptDate);

        return operationsMapper.toDeliveryAttemptResponse(
                attempt, nextAttemptDate, outcome == FailedDeliveryOutcome.RETURN_TO_SENDER);
    }

    /**
     * Returns one page of failed attempts after which the shipment can neither be delivered nor returned,
     * so an administrator can decide what happens next.
     *
     * @param pageable requested page; sorting is limited to {@code attemptedAt}
     * @return the requested page of attempts that need intervention
     * @throws pl.wolfship.common.exception.InvalidSortPropertyException if sorting uses an unsupported property
     */
    @Transactional(readOnly = true)
    public Page<EscalationResponse> getEscalations(Pageable pageable) {
        log.info("Getting deliveries needing intervention, page: {}", pageable.getPageNumber());
        sortValidator.validate(pageable, SORTABLE_PROPERTIES);

        return deliveryAttemptRepository.findAllByRequiresInterventionTrue(pageable)
                .map(operationsMapper::toEscalationResponse);
    }

    private Task findTask(UUID taskId) {
        return taskRepository.findById(taskId)
                .orElseThrow(() -> new TaskNotFoundException("Task not found: " + taskId));
    }

    private void validateReportable(Task task, Courier courier) {
        if (!task.isAssignedTo(courier)) {
            log.warn("Courier {} tried to report a failed attempt for task {} but is not authorized",
                    courier.getId(), task.getId());
            throw new UnauthorizedScanException(task.getTrackingNumber());
        }
        if (task.getTaskType() != TaskType.DELIVERY || task.getTaskStatus() != TaskStatus.PENDING) {
            throw new FailedAttemptNotAllowedException(task.getId());
        }
    }

    private Task findCompletedHubPickup(Task delivery) {
        Task hubPickup = taskRepository
                .findByShipmentIdAndSequenceOrder(delivery.getShipmentId(), delivery.getSequenceOrder() - 1)
                .orElseThrow(() -> new TaskNotFoundException(
                        "Previous task not found for shipment: " + delivery.getTrackingNumber()));
        if (hubPickup.getTaskStatus() != TaskStatus.COMPLETED) {
            throw new TaskNotCompletedException(delivery.getTrackingNumber(), hubPickup.getTaskType().name());
        }
        return hubPickup;
    }

    private int nextAttemptNumber(Task delivery) {
        return deliveryAttemptRepository
                .countByShipmentIdAndDirection(delivery.getShipmentId(), delivery.getDirection()) + 1;
    }

    private DeliveryAttempt saveAttempt(Task delivery, FailedAttemptRequest request, int attemptNumber,
                                        FailedDeliveryOutcome outcome) {
        return deliveryAttemptRepository.save(DeliveryAttempt.builder()
                .task(delivery)
                .shipmentId(delivery.getShipmentId())
                .courierId(delivery.getCourier().getId())
                .direction(delivery.getDirection())
                .attemptNumber(attemptNumber)
                .reason(request.reason())
                .note(request.note())
                .requiresIntervention(outcome == FailedDeliveryOutcome.REQUIRES_INTERVENTION)
                .attemptedAt(Instant.now(clock))
                .build());
    }

    private LocalDate planRetry(Task hubPickup, Task delivery) {
        LocalDate nextAttemptDate = calendar.nextWorkingDay(calendar.today());
        taskRepository.saveAll(taskChainPlanner.planRetry(hubPickup, delivery, nextAttemptDate));
        return nextAttemptDate;
    }

    private void publishFailure(Task delivery, DeliveryAttempt attempt, FailedDeliveryOutcome outcome,
                                LocalDate nextAttemptDate) {
        eventPublisher.publishEvent(new DeliveryAttemptFailedEvent(
                UUID.randomUUID(),
                attempt.getAttemptedAt(),
                attempt.getShipmentId(),
                delivery.getTrackingNumber(),
                attempt.getDirection(),
                delivery.getSequenceOrder(),
                attempt.getAttemptNumber(),
                attempt.getReason(),
                attempt.getCourierId(),
                nextAttemptDate,
                outcome == FailedDeliveryOutcome.RETURN_TO_SENDER,
                outcome == FailedDeliveryOutcome.REQUIRES_INTERVENTION,
                delivery.getRecipientEmail()
        ));

        log.info("Delivery attempt {} of shipment {} failed: {}, next attempt: {}",
                attempt.getAttemptNumber(), delivery.getTrackingNumber(), attempt.getReason(), nextAttemptDate);
    }
}
