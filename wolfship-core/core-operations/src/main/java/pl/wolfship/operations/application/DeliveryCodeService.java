package pl.wolfship.operations.application;

import pl.wolfship.common.time.BusinessCalendar;
import pl.wolfship.events.DeliveryCodeIssuedEvent;
import pl.wolfship.operations.domain.exception.DeliveryCodeIssueLimitExceededException;
import pl.wolfship.operations.domain.exception.DeliveryCodeLockedException;
import pl.wolfship.operations.domain.exception.InvalidDeliveryCodeException;
import pl.wolfship.operations.domain.exception.TaskNotCompletedException;
import pl.wolfship.operations.domain.exception.TaskNotFoundException;
import pl.wolfship.operations.domain.exception.TaskNotPendingException;
import pl.wolfship.operations.domain.exception.UnauthorizedScanException;
import pl.wolfship.operations.domain.model.Courier;
import pl.wolfship.operations.domain.model.DeliveryCode;
import pl.wolfship.operations.domain.model.Task;
import pl.wolfship.operations.domain.model.TaskStatus;
import pl.wolfship.operations.domain.model.TaskType;
import pl.wolfship.operations.domain.repository.DeliveryCodeRepository;
import pl.wolfship.operations.domain.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Issues and verifies one-time codes that prove a shipment was handed over to its recipient.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeliveryCodeService {

    private static final int CODE_BOUND = 1_000_000;
    private static final String CODE_FORMAT = "%06d";

    private final SecureRandom random = new SecureRandom();
    private final DeliveryCodeRepository deliveryCodeRepository;
    private final TaskRepository taskRepository;
    private final CourierService courierService;
    private final PasswordEncoder passwordEncoder;
    private final DeliveryCodeProperties properties;
    private final BusinessCalendar calendar;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    /**
     * Issues the code for the delivery that follows a hub pickup, in the transaction of the pickup scan.
     *
     * @param hubPickup hub pickup task that has just been completed
     * @throws TaskNotFoundException if no delivery follows the pickup
     */
    @Transactional
    public void issueAfterHubPickup(Task hubPickup) {
        Task delivery = taskRepository
                .findByShipmentIdAndSequenceOrder(hubPickup.getShipmentId(), hubPickup.getSequenceOrder() + 1)
                .orElseThrow(() -> new TaskNotFoundException(
                        "Delivery task not found for shipment: " + hubPickup.getTrackingNumber()));
        issue(delivery);
    }

    /**
     * Replaces the code of a shipment that is out for delivery, for example when the message was lost or the code
     * is locked. The previous code stops working.
     *
     * @param taskId identifier of the delivery task
     * @param userId identifier of the authenticated courier user
     * @throws pl.wolfship.operations.domain.exception.CourierNotFoundException if the user has no courier profile
     * @throws TaskNotFoundException if the task does not exist
     * @throws UnauthorizedScanException if the task is not assigned to this courier
     * @throws TaskNotPendingException if the task is already closed
     * @throws TaskNotCompletedException if the shipment has not been picked up from the hub yet
     * @throws DeliveryCodeIssueLimitExceededException if the daily limit of codes is reached
     */
    @Transactional
    public void reissue(UUID taskId, UUID userId) {
        Courier courier = courierService.getCourierByUserId(userId);
        Task delivery = taskRepository.findById(taskId)
                .orElseThrow(() -> new TaskNotFoundException("Task not found: " + taskId));
        if (!delivery.isAssignedTo(courier)) {
            throw new UnauthorizedScanException(delivery.getTrackingNumber());
        }
        if (delivery.getTaskStatus() != TaskStatus.PENDING) {
            throw new TaskNotPendingException(taskId);
        }

        taskRepository.lockShipment(delivery.getShipmentId());
        DeliveryCode activeCode = deliveryCodeRepository.findByTaskIdAndRevokedAtIsNullAndUsedAtIsNull(taskId)
                .orElseThrow(() -> new TaskNotCompletedException(
                        delivery.getTrackingNumber(), TaskType.HUB_PICKUP.name()));
        if (deliveryCodeRepository.countByTaskIdAndValidOn(taskId, calendar.today()) >= properties.maxIssuesPerDay()) {
            throw new DeliveryCodeIssueLimitExceededException(delivery.getTrackingNumber());
        }

        activeCode.revoke(clock);
        deliveryCodeRepository.saveAndFlush(activeCode);
        issue(delivery);
    }

    /**
     * Checks the code given by the recipient and marks it as used. Takes the shipment lock, so parallel requests
     * cannot get around the limit of wrong attempts. Has no transaction settings of its own, because the caller
     * has to commit the counter of wrong attempts even though the scan is rejected.
     *
     * @param delivery delivery task being completed
     * @param rawCode  code entered by the courier, may be {@code null}
     * @throws InvalidDeliveryCodeException if the code is missing, wrong or expired
     * @throws DeliveryCodeLockedException if there were too many wrong attempts
     */
    public void verify(Task delivery, String rawCode) {
        String trackingNumber = delivery.getTrackingNumber();
        if (rawCode == null) {
            throw new InvalidDeliveryCodeException("Delivery code is required for shipment: " + trackingNumber);
        }

        taskRepository.lockShipment(delivery.getShipmentId());
        DeliveryCode code = deliveryCodeRepository.findByTaskIdAndRevokedAtIsNullAndUsedAtIsNull(delivery.getId())
                .orElseThrow(() -> new InvalidDeliveryCodeException(
                        "No active delivery code for shipment: " + trackingNumber));

        if (code.isLocked()) {
            throw new DeliveryCodeLockedException(trackingNumber);
        }
        if (code.isExpired(calendar.today())) {
            throw new InvalidDeliveryCodeException("Delivery code has expired for shipment: " + trackingNumber);
        }
        if (!code.matches(rawCode, passwordEncoder)) {
            code.registerFailedAttempt();
            deliveryCodeRepository.save(code);
            log.warn("Wrong delivery code for shipment {}, failed attempts: {}", trackingNumber, code.getFailedAttempts());
            throw new InvalidDeliveryCodeException("Wrong delivery code for shipment: " + trackingNumber);
        }

        code.markUsed(clock);
        deliveryCodeRepository.save(code);
    }

    /**
     * Withdraws the active code of a delivery that is completed without it. Does nothing when there is none.
     *
     * @param delivery delivery task being completed
     */
    @Transactional
    public void revokeActive(Task delivery) {
        deliveryCodeRepository.findByTaskIdAndRevokedAtIsNullAndUsedAtIsNull(delivery.getId())
                .ifPresent(code -> code.revoke(clock));
    }

    private void issue(Task delivery) {
        String rawCode = CODE_FORMAT.formatted(random.nextInt(CODE_BOUND));
        LocalDate today = calendar.today();
        Instant issuedAt = Instant.now(clock);

        deliveryCodeRepository.save(
                new DeliveryCode(delivery.getId(), passwordEncoder.encode(rawCode), today, issuedAt));
        eventPublisher.publishEvent(new DeliveryCodeIssuedEvent(
                UUID.randomUUID(),
                issuedAt,
                delivery.getShipmentId(),
                delivery.getTrackingNumber(),
                delivery.getDirection(),
                delivery.getRecipientEmail(),
                rawCode,
                today));

        log.info("Delivery code issued for shipment {}", delivery.getTrackingNumber());
    }
}
