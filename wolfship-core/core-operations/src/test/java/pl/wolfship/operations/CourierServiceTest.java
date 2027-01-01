package pl.wolfship.operations;

import pl.wolfship.operations.api.dto.AssignCourierRequest;
import pl.wolfship.operations.api.mapper.OperationsMapper;
import pl.wolfship.operations.application.CourierService;
import pl.wolfship.operations.application.TaskChainPlanner;
import pl.wolfship.operations.domain.exception.CourierAlreadyExistsException;
import pl.wolfship.operations.domain.exception.CourierNotEligibleForTaskException;
import pl.wolfship.operations.domain.exception.InvalidCourierAssignmentException;
import pl.wolfship.operations.domain.exception.TaskNotPendingException;
import pl.wolfship.operations.domain.model.*;
import pl.wolfship.operations.domain.repository.CancelledShipmentRepository;
import pl.wolfship.operations.domain.repository.CourierRepository;
import pl.wolfship.operations.domain.repository.TaskRepository;
import pl.wolfship.events.RouteCalculatedEvent;
import pl.wolfship.events.RouteDirection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("CourierService")
class CourierServiceTest {

    @Mock private CourierRepository courierRepository;
    @Mock private TaskRepository taskRepository;
    @Mock private OperationsMapper operationsMapper;
    @Mock private CancelledShipmentRepository cancelledShipmentRepository;
    @Mock private ApplicationEventPublisher eventPublisher;

    private CourierService courierService;

    private final UUID shipmentId = UUID.randomUUID();
    private final UUID sourceZoneId = UUID.randomUUID();
    private final UUID targetZoneId = UUID.randomUUID();
    private final UUID hubWAW = UUID.randomUUID();
    private final UUID hubLOD = UUID.randomUUID();
    private final UUID hubKTW = UUID.randomUUID();
    private final UUID hubKRK = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        courierService = new CourierService(
                courierRepository, taskRepository, new TaskChainPlanner(), operationsMapper,
                cancelledShipmentRepository, eventPublisher, Clock.systemUTC());
    }

    private Courier anyCourier() {
        return Courier.builder()
                .id(UUID.randomUUID())
                .userId(UUID.randomUUID())
                .active(true)
                .build();
    }

    @Nested
    @DisplayName("createTasksForRoute")
    class CreateTasks {

        @Test
        @DisplayName("should create 7 tasks for 4-hub route with correct sequence")
        void shouldCreate7TasksForFourHubRoute() {
            // given
            List<UUID> hubSequence = List.of(hubWAW, hubLOD, hubKTW, hubKRK);
            RouteCalculatedEvent event = new RouteCalculatedEvent(
                    UUID.randomUUID(), Instant.now(), shipmentId, "WLF-123", RouteDirection.OUTBOUND,
                    sourceZoneId, targetZoneId,
                    hubWAW, hubKRK,
                    hubSequence, "receiver@test.com");

            when(courierRepository.findByZoneIdAndActiveTrueOrderByWorkload(any()))
                    .thenReturn(List.of(anyCourier()));
            when(courierRepository.findBySourceHubIdAndTargetHubIdAndActiveTrueOrderByWorkload(any(), any()))
                    .thenReturn(List.of(anyCourier()));

            // when
            courierService.createTasksForRoute(event);

            // then
            @SuppressWarnings("unchecked")
            ArgumentCaptor<List<Task>> captor = ArgumentCaptor.forClass(List.class);
            verify(taskRepository).saveAll(captor.capture());

            List<Task> tasks = captor.getValue();

            assertThat(tasks).hasSize(7);

            assertThat(tasks).extracting(Task::getTaskType).containsExactly(
                    TaskType.PICKUP,
                    TaskType.HUB_DROPOFF,
                    TaskType.LINE_HAUL,
                    TaskType.LINE_HAUL,
                    TaskType.LINE_HAUL,
                    TaskType.HUB_PICKUP,
                    TaskType.DELIVERY);

            assertThat(tasks).extracting(Task::getSequenceOrder)
                    .containsExactly(1, 2, 3, 4, 5, 6, 7);

            assertThat(tasks).allMatch(t -> t.getTaskStatus() == TaskStatus.PENDING);
        }

        @Test
        @DisplayName("should create 5 tasks for 2-hub route")
        void shouldCreate5TasksForTwoHubRoute() {
            // given
            List<UUID> hubSequence = List.of(hubWAW, hubLOD);
            RouteCalculatedEvent event = new RouteCalculatedEvent(
                    UUID.randomUUID(), Instant.now(), shipmentId, "WLF-456", RouteDirection.OUTBOUND,
                    sourceZoneId, targetZoneId,
                    hubWAW, hubLOD,
                    hubSequence, "receiver@test.com");

            when(courierRepository.findByZoneIdAndActiveTrueOrderByWorkload(any()))
                    .thenReturn(List.of(anyCourier()));
            when(courierRepository.findBySourceHubIdAndTargetHubIdAndActiveTrueOrderByWorkload(any(), any()))
                    .thenReturn(List.of(anyCourier()));

            // when
            courierService.createTasksForRoute(event);

            // then
            @SuppressWarnings("unchecked")
            ArgumentCaptor<List<Task>> captor = ArgumentCaptor.forClass(List.class);
            verify(taskRepository).saveAll(captor.capture());

            List<Task> tasks = captor.getValue();

            assertThat(tasks).hasSize(5);
            assertThat(tasks).extracting(Task::getTaskType).containsExactly(
                    TaskType.PICKUP,
                    TaskType.HUB_DROPOFF,
                    TaskType.LINE_HAUL,
                    TaskType.HUB_PICKUP,
                    TaskType.DELIVERY);
        }

        @Test
        @DisplayName("should not create tasks for shipment cancelled before routing finished")
        void shouldSkipCancelledShipment() {
            RouteCalculatedEvent event = new RouteCalculatedEvent(
                    UUID.randomUUID(), Instant.now(), shipmentId, "WLF-789", RouteDirection.OUTBOUND,
                    sourceZoneId, targetZoneId,
                    hubWAW, hubLOD,
                    List.of(hubWAW, hubLOD), "receiver@test.com");
            when(cancelledShipmentRepository.existsById(shipmentId)).thenReturn(true);

            courierService.createTasksForRoute(event);

            verifyNoInteractions(courierRepository);
            verify(taskRepository, never()).saveAll(any());
        }
    }

    @Nested
    @DisplayName("assignCourierToTask")
    class AssignCourierToTask {

        private static final UUID ZONE_ID = UUID.randomUUID();
        private static final UUID SOURCE_HUB_ID = UUID.randomUUID();
        private static final UUID TARGET_HUB_ID = UUID.randomUUID();

        static Stream<Arguments> ineligibleCouriers() {
            Task delivery = task(TaskType.DELIVERY).zoneId(ZONE_ID).build();
            Task lineHaul = task(TaskType.LINE_HAUL).sourceHubId(SOURCE_HUB_ID).targetHubId(TARGET_HUB_ID).build();
            return Stream.of(
                    Arguments.of("inactive courier", delivery, courier().zoneId(ZONE_ID).active(false).build()),
                    Arguments.of("courier of another zone", delivery, courier().zoneId(UUID.randomUUID()).build()),
                    Arguments.of("line-haul courier of the opposite direction", lineHaul,
                            courier().sourceHubId(TARGET_HUB_ID).targetHubId(SOURCE_HUB_ID).build()));
        }

        private static Task.TaskBuilder task(TaskType type) {
            return Task.builder().id(UUID.randomUUID()).shipmentId(UUID.randomUUID()).taskType(type);
        }

        private static Courier.CourierBuilder courier() {
            return Courier.builder().id(UUID.randomUUID()).userId(UUID.randomUUID());
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("ineligibleCouriers")
        @DisplayName("rejects courier who cannot perform the task")
        void rejectsIneligibleCourier(String description, Task task, Courier courier) {
            when(taskRepository.findById(task.getId())).thenReturn(Optional.of(task));
            when(courierRepository.findById(courier.getId())).thenReturn(Optional.of(courier));

            assertThatThrownBy(() -> courierService.assignCourierToTask(task.getId(), courier.getId()))
                    .isInstanceOf(CourierNotEligibleForTaskException.class);

            assertThat(task.getCourier()).isNull();
            verifyNoInteractions(eventPublisher);
        }

        @Test
        @DisplayName("rejects closed task")
        void rejectsClosedTask() {
            Task task = task(TaskType.DELIVERY).taskStatus(TaskStatus.COMPLETED).build();
            when(taskRepository.findById(task.getId())).thenReturn(Optional.of(task));

            assertThatThrownBy(() -> courierService.assignCourierToTask(task.getId(), UUID.randomUUID()))
                    .isInstanceOf(TaskNotPendingException.class);
        }
    }

    @Nested
    @DisplayName("assignCourier — validation")
    class AssignCourierValidation {

        @Test
        @DisplayName("should reject zone courier without zoneId")
        void shouldRejectZoneCourierWithoutZone() {
            AssignCourierRequest request = new AssignCourierRequest(
                    UUID.randomUUID(), CourierType.ZONE_COURIER,
                    null, null, null);

            assertThatThrownBy(() -> courierService.assignCourier(request))
                    .isInstanceOf(InvalidCourierAssignmentException.class)
                    .hasMessageContaining("zoneId");

            verify(courierRepository, never()).save(any());
        }

        @Test
        @DisplayName("should reject line haul courier without hubs")
        void shouldRejectLineHaulWithoutHubs() {
            AssignCourierRequest request = new AssignCourierRequest(
                    UUID.randomUUID(), CourierType.LINE_HAUL_COURIER,
                    null, null, null);

            assertThatThrownBy(() -> courierService.assignCourier(request))
                    .isInstanceOf(InvalidCourierAssignmentException.class)
                    .hasMessageContaining("sourceHubId");

            verify(courierRepository, never()).save(any());
        }

        @Test
        @DisplayName("should reject second courier profile for the same user")
        void shouldRejectSecondProfileForSameUser() {
            UUID userId = UUID.randomUUID();
            AssignCourierRequest request = new AssignCourierRequest(
                    userId, CourierType.ZONE_COURIER,
                    sourceZoneId, null, null);
            when(courierRepository.existsByUserId(userId)).thenReturn(true);

            assertThatThrownBy(() -> courierService.assignCourier(request))
                    .isInstanceOf(CourierAlreadyExistsException.class);

            verify(courierRepository, never()).save(any());
        }
    }
}