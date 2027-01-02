package pl.wolfship.operations;

import pl.wolfship.common.time.BusinessCalendar;
import pl.wolfship.operations.api.dto.ManualDeliveryRequest;
import pl.wolfship.operations.api.dto.ScanRequest;
import pl.wolfship.operations.api.mapper.OperationsMapper;
import pl.wolfship.operations.application.CourierService;
import pl.wolfship.operations.application.DeliveryCodeService;
import pl.wolfship.operations.application.OperationsService;
import pl.wolfship.events.ShipmentScannedEvent;
import pl.wolfship.events.TaskCompletionStatus;
import pl.wolfship.operations.domain.exception.ManualDeliveryNotAllowedException;
import pl.wolfship.operations.domain.exception.TaskNotCompletedException;
import pl.wolfship.operations.domain.exception.TaskNotFoundException;
import pl.wolfship.operations.domain.exception.UnauthorizedScanException;
import pl.wolfship.operations.domain.model.*;
import pl.wolfship.operations.domain.repository.CancelledShipmentRepository;
import pl.wolfship.operations.domain.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static pl.wolfship.support.TaskBuilder.aTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("OperationsService")
class OperationsServiceTest {

    private static final Instant NOW = Instant.parse("2026-09-19T10:00:00Z");

    @Mock private TaskRepository taskRepository;
    @Mock private CourierService courierService;
    @Mock private DeliveryCodeService deliveryCodeService;
    @Mock private OperationsMapper operationsMapper;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private CancelledShipmentRepository cancelledShipmentRepository;
    @Mock private BusinessCalendar calendar;

    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private OperationsService operationsService;

    private final UUID userId = UUID.randomUUID();
    private final UUID courierId = UUID.randomUUID();
    private final UUID shipmentId = UUID.randomUUID();
    private final String trackingNumber = "WLF-20260506-ABC";

    @BeforeEach
    void setUp() {
        operationsService = new OperationsService(
                taskRepository, courierService, deliveryCodeService, operationsMapper, eventPublisher,
                cancelledShipmentRepository, calendar, clock);
    }

    private Courier courier(UUID id) {
        return Courier.builder()
                .id(id)
                .userId(UUID.randomUUID())
                .courierType(CourierType.ZONE_COURIER)
                .active(true)
                .build();
    }

    private Task pendingTask(Courier courier, TaskType type, int sequenceOrder) {
        return aTask()
                .withShipmentId(shipmentId)
                .withTrackingNumber(trackingNumber)
                .withCourier(courier)
                .withType(type)
                .withSequenceOrder(sequenceOrder)
                .build();
    }

    private void mockScanSetup(Task task, Courier scanningCourier) {
        when(courierService.getCourierByUserId(userId)).thenReturn(scanningCourier);
        when(taskRepository.findFirstByTrackingNumberAndTaskStatusOrderBySequenceOrder(
                trackingNumber, TaskStatus.PENDING)).thenReturn(Optional.of(task));

        if (task.getSequenceOrder() > 1) {
            Task previous = aTask()
                    .withShipmentId(shipmentId)
                    .withStatus(TaskStatus.COMPLETED)
                    .withSequenceOrder(task.getSequenceOrder() - 1)
                    .build();
            when(taskRepository.findByShipmentIdAndSequenceOrder(
                    shipmentId, task.getSequenceOrder() - 1))
                    .thenReturn(Optional.of(previous));
        }
    }

    @Nested
    @DisplayName("scanShipment — success")
    class ScanSuccess {

        @Test
        @DisplayName("should complete first task and publish PICKED_UP event")
        void shouldCompleteFirstTask() {
            Courier courier = courier(courierId);
            Task task = pendingTask(courier, TaskType.PICKUP, 1);
            mockScanSetup(task, courier);

            operationsService.scanShipment(new ScanRequest(trackingNumber, null), userId);

            assertThat(task.getTaskStatus()).isEqualTo(TaskStatus.COMPLETED);
            verify(taskRepository).save(task);

            ArgumentCaptor<ShipmentScannedEvent> captor =
                    ArgumentCaptor.forClass(ShipmentScannedEvent.class);
            verify(eventPublisher).publishEvent(captor.capture());

            ShipmentScannedEvent event = captor.getValue();
            assertThat(event.shipmentId()).isEqualTo(shipmentId);
            assertThat(event.trackingNumber()).isEqualTo(trackingNumber);
            assertThat(event.completionStatus()).isEqualTo(TaskCompletionStatus.PICKED_UP);
            assertThat(event.courierId()).isEqualTo(courierId);
            assertThat(event.receiverEmail()).isEqualTo("receiver@test.com");
        }

        @Test
        @DisplayName("should complete later task when previous is completed")
        void shouldCompleteTaskWhenPreviousCompleted() {
            Courier courier = courier(courierId);
            Task task = pendingTask(courier, TaskType.LINE_HAUL, 3);
            mockScanSetup(task, courier);

            operationsService.scanShipment(new ScanRequest(trackingNumber, null), userId);

            assertThat(task.getTaskStatus()).isEqualTo(TaskStatus.COMPLETED);

            ArgumentCaptor<ShipmentScannedEvent> captor = ArgumentCaptor.forClass(ShipmentScannedEvent.class);
            verify(eventPublisher).publishEvent(captor.capture());
            assertThat(captor.getValue().completionStatus()).isEqualTo(TaskCompletionStatus.IN_TRANSIT);
        }

        @Test
        @DisplayName("should report source hub as location of hub pickup")
        void reportsSourceHubAsHubPickupLocation() {
            UUID sourceHubId = UUID.randomUUID();
            Courier courier = courier(courierId);
            Task task = aTask()
                    .withShipmentId(shipmentId)
                    .withTrackingNumber(trackingNumber)
                    .withCourier(courier)
                    .withType(TaskType.HUB_PICKUP)
                    .withSequenceOrder(4)
                    .withSourceHubId(sourceHubId)
                    .build();
            mockScanSetup(task, courier);

            operationsService.scanShipment(new ScanRequest(trackingNumber, null), userId);

            ArgumentCaptor<ShipmentScannedEvent> captor = ArgumentCaptor.forClass(ShipmentScannedEvent.class);
            verify(eventPublisher).publishEvent(captor.capture());
            assertThat(captor.getValue().location()).isEqualTo("Hub " + sourceHubId);
        }
    }

    @Nested
    @DisplayName("scanShipment — validation errors")
    class ScanErrors {

        @Test
        @DisplayName("should throw when shipment has no pending task (e.g. all cancelled)")
        void shouldThrowWhenNoPendingTask() {
            Courier courier = courier(courierId);
            when(courierService.getCourierByUserId(userId)).thenReturn(courier);
            when(taskRepository.findFirstByTrackingNumberAndTaskStatusOrderBySequenceOrder(
                    trackingNumber, TaskStatus.PENDING)).thenReturn(Optional.empty());

            ScanRequest request = new ScanRequest(trackingNumber, null);

            assertThatThrownBy(() -> operationsService.scanShipment(request, userId))
                    .isInstanceOf(TaskNotFoundException.class);

            verify(taskRepository, never()).save(any());
            verify(eventPublisher, never()).publishEvent(any());
        }

        @Test
        @DisplayName("should throw when previous task not completed")
        void shouldThrowWhenPreviousNotCompleted() {
            Courier courier = courier(courierId);
            Task task = pendingTask(courier, TaskType.LINE_HAUL, 3);

            when(courierService.getCourierByUserId(userId)).thenReturn(courier);
            when(taskRepository.findFirstByTrackingNumberAndTaskStatusOrderBySequenceOrder(
                    trackingNumber, TaskStatus.PENDING)).thenReturn(Optional.of(task));

            Task previousPending = pendingTask(courier, TaskType.HUB_DROPOFF, 2);
            when(taskRepository.findByShipmentIdAndSequenceOrder(shipmentId, 2))
                    .thenReturn(Optional.of(previousPending));

            ScanRequest request = new ScanRequest(trackingNumber, null);

            assertThatThrownBy(() -> operationsService.scanShipment(request, userId))
                    .isInstanceOf(TaskNotCompletedException.class);

            verify(taskRepository, never()).save(any());
            verify(eventPublisher, never()).publishEvent(any());
        }

        @Test
        @DisplayName("should throw when courier is not authorized for the task")
        void shouldThrowWhenCourierNotAuthorized() {
            Courier scanningCourier = courier(courierId);
            Courier assignedCourier = courier(UUID.randomUUID());
            Task task = pendingTask(assignedCourier, TaskType.PICKUP, 1);

            when(courierService.getCourierByUserId(userId)).thenReturn(scanningCourier);
            when(taskRepository.findFirstByTrackingNumberAndTaskStatusOrderBySequenceOrder(
                    trackingNumber, TaskStatus.PENDING)).thenReturn(Optional.of(task));

            ScanRequest request = new ScanRequest(trackingNumber, null);

            assertThatThrownBy(() -> operationsService.scanShipment(request, userId))
                    .isInstanceOf(UnauthorizedScanException.class);

            verify(taskRepository, never()).save(any());
        }

        @Test
        @DisplayName("should throw when task has no courier assigned")
        void shouldThrowWhenTaskHasNoCourier() {
            Courier scanningCourier = courier(courierId);
            Task task = pendingTask(null, TaskType.PICKUP, 1);

            when(courierService.getCourierByUserId(userId)).thenReturn(scanningCourier);
            when(taskRepository.findFirstByTrackingNumberAndTaskStatusOrderBySequenceOrder(
                    trackingNumber, TaskStatus.PENDING)).thenReturn(Optional.of(task));

            ScanRequest request = new ScanRequest(trackingNumber, null);

            assertThatThrownBy(() -> operationsService.scanShipment(request, userId))
                    .isInstanceOf(UnauthorizedScanException.class);

            verify(taskRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("completion status resolution")
    class StatusResolution {

        private TaskCompletionStatus scanAndCaptureStatus(TaskType type, int sequenceOrder) {
            Courier courier = courier(courierId);
            Task task = pendingTask(courier, type, sequenceOrder);
            mockScanSetup(task, courier);

            operationsService.scanShipment(new ScanRequest(trackingNumber, null), userId);

            ArgumentCaptor<ShipmentScannedEvent> captor =
                    ArgumentCaptor.forClass(ShipmentScannedEvent.class);
            verify(eventPublisher).publishEvent(captor.capture());
            return captor.getValue().completionStatus();
        }

        @ParameterizedTest(name = "{0} → {2}")
        @CsvSource({
                "PICKUP, 1, PICKED_UP",
                "HUB_DROPOFF, 2, IN_HUB",
                "LINE_HAUL, 3, IN_TRANSIT",
                "HUB_PICKUP, 4, OUT_FOR_DELIVERY",
                "DELIVERY, 5, DELIVERED"
        })
        @DisplayName("maps completed task type to shipment status")
        void mapsTaskTypeToCompletionStatus(TaskType type, int sequenceOrder, TaskCompletionStatus expected) {
            assertThat(scanAndCaptureStatus(type, sequenceOrder)).isEqualTo(expected);
        }
    }

    @Nested
    @DisplayName("confirmDelivery")
    class ConfirmDelivery {

        static Stream<Arguments> deliveriesNotAllowedToConfirm() {
            Courier courier = Courier.builder().id(UUID.randomUUID()).build();
            return Stream.of(
                    Arguments.of("task other than delivery", TaskType.LINE_HAUL, TaskStatus.PENDING, courier,
                            TaskStatus.COMPLETED),
                    Arguments.of("closed delivery", TaskType.DELIVERY, TaskStatus.COMPLETED, courier,
                            TaskStatus.COMPLETED),
                    Arguments.of("delivery without courier", TaskType.DELIVERY, TaskStatus.PENDING, null,
                            TaskStatus.COMPLETED),
                    Arguments.of("shipment still in hub", TaskType.DELIVERY, TaskStatus.PENDING, courier,
                            TaskStatus.PENDING));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("deliveriesNotAllowedToConfirm")
        @DisplayName("rejects task that is not out for delivery")
        void rejectsTaskNotOutForDelivery(String description, TaskType type, TaskStatus status, Courier courier,
                                          TaskStatus previousStatus) {
            UUID taskId = UUID.randomUUID();
            Task task = aTask().withShipmentId(shipmentId).withCourier(courier).withType(type).withStatus(status)
                    .withSequenceOrder(5).build();
            Task previous = aTask().withStatus(previousStatus).build();
            when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));
            lenient().when(taskRepository.findByShipmentIdAndSequenceOrder(shipmentId, 4))
                    .thenReturn(Optional.of(previous));

            assertThatThrownBy(() -> operationsService.confirmDelivery(
                    taskId, new ManualDeliveryRequest("Kod nie dotarł"), userId))
                    .isInstanceOf(ManualDeliveryNotAllowedException.class);

            verifyNoInteractions(eventPublisher, deliveryCodeService);
        }
    }

    @Nested
    @DisplayName("cancelShipmentOperations")
    class CancelShipmentOperations {

        @Test
        @DisplayName("records shipment as cancelled at clock time")
        void recordsCancelledShipment() {
            when(taskRepository.findAllByShipmentIdAndTaskStatus(shipmentId, TaskStatus.PENDING)).thenReturn(List.of());

            operationsService.cancelShipmentOperations(shipmentId);

            ArgumentCaptor<CancelledShipment> captor = ArgumentCaptor.forClass(CancelledShipment.class);
            verify(cancelledShipmentRepository).save(captor.capture());
            assertThat(captor.getValue().getShipmentId()).isEqualTo(shipmentId);
            assertThat(captor.getValue().getCancelledAt()).isEqualTo(NOW);
        }

        @Test
        @DisplayName("cancels pending tasks of the shipment")
        void cancelsPendingTasks() {
            Task pickup = pendingTask(courier(courierId), TaskType.PICKUP, 1);
            Task dropoff = pendingTask(courier(courierId), TaskType.HUB_DROPOFF, 2);
            when(taskRepository.findAllByShipmentIdAndTaskStatus(shipmentId, TaskStatus.PENDING))
                    .thenReturn(List.of(pickup, dropoff));

            operationsService.cancelShipmentOperations(shipmentId);

            assertThat(List.of(pickup, dropoff)).extracting(Task::getTaskStatus)
                    .containsOnly(TaskStatus.CANCELLED);
        }
    }
}
