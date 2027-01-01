package pl.wolfship.shipping.integration;

import pl.wolfship.events.DeliveryFailureReason;
import pl.wolfship.operations.domain.model.Courier;
import pl.wolfship.operations.domain.model.CourierType;
import pl.wolfship.operations.domain.model.Task;
import pl.wolfship.operations.domain.model.TaskStatus;
import pl.wolfship.operations.domain.model.TaskType;
import pl.wolfship.operations.domain.repository.TaskRepository;
import pl.wolfship.support.IntegrationTest;
import pl.wolfship.support.ShipmentScanner;
import pl.wolfship.support.UserSeeder;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static pl.wolfship.support.GeocodingStubs.KRAKOW;
import static pl.wolfship.support.GeocodingStubs.WARSAW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@DisplayName("Courier assignment and stop access — end to end")
class CourierAssignmentIntegrationTest extends IntegrationTest {

    private static final Duration ASYNC_TIMEOUT = Duration.ofSeconds(10);

    @Autowired private UserSeeder userSeeder;
    @Autowired private ShipmentScanner scanner;
    @Autowired private TaskRepository taskRepository;
    @Autowired private JdbcTemplate jdbcTemplate;

    private final List<Courier> spareCouriers = new ArrayList<>();
    private String adminToken;
    private String senderToken;
    private UUID unstaffedZoneId;

    @BeforeEach
    void setUp() {
        userSeeder.seedAdmin();
        userSeeder.seedCouriers();
        adminToken = api.login(UserSeeder.ADMIN_EMAIL, UserSeeder.PASSWORD);
        senderToken = api.register("sender-" + UUID.randomUUID() + "@test.com");
    }

    @AfterEach
    void restoreCouriers() {
        jdbcTemplate.update("UPDATE couriers SET active = TRUE WHERE zone_id = ?", unstaffedZoneId);
        spareCouriers.forEach(courier ->
                jdbcTemplate.update("UPDATE couriers SET active = FALSE WHERE id = ?", courier.getId()));
    }

    @Test
    @DisplayName("shipment gets all tasks when two line-haul couriers serve one hub connection")
    void plansTasksForConnectionWithTwoLineHaulCouriers() {
        List<Task> tasks = awaitTasks(createShipment());
        Task lineHaul = taskOfType(tasks, TaskType.LINE_HAUL);
        seedSpare(Courier.builder()
                .courierType(CourierType.LINE_HAUL_COURIER)
                .sourceHubId(lineHaul.getSourceHubId())
                .targetHubId(lineHaul.getTargetHubId()));

        List<Task> tasksWithTwoCouriers = awaitTasks(createShipment());

        assertThat(tasksWithTwoCouriers).hasSameSizeAs(tasks).allMatch(task -> task.getCourier() != null);
    }

    @Test
    @DisplayName("admin assigns couriers and each sees only the address of the own stop")
    void assignedCourierSeesOnlyOwnStop() {
        String trackingNumber = createShipmentWithoutPickupCourier();
        List<Task> tasks = awaitTasks(trackingNumber);
        Task pickup = taskOfType(tasks, TaskType.PICKUP);
        Courier pickupCourier = seedSpareZoneCourier(pickup.getZoneId());
        String pickupToken = login(pickupCourier);
        assertThat(api.courierStops(pickupToken, trackingNumber).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        assign(pickup, pickupCourier);
        assign(taskOfType(tasks, TaskType.HUB_DROPOFF), pickupCourier);

        assertThat(api.myTasks(pickupToken).getBody()).contains(trackingNumber);
        awaitStop(pickupToken, trackingNumber, "SENDER");
        assertThat(api.getShipment(pickupToken, trackingNumber).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(api.getLabel(pickupToken, trackingNumber).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        scanner.scanUntil(api, TaskType.LINE_HAUL, trackingNumber);
        assertThat(api.courierStops(scanner.nextCourierToken(api, trackingNumber), trackingNumber).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        scanner.scanUntil(api, TaskType.DELIVERY, trackingNumber);
        String failedCourierToken = scanner.nextCourierToken(api, trackingNumber);
        awaitStop(failedCourierToken, trackingNumber, "RECEIVER");
        api.reportFailedAttempt(failedCourierToken, scanner.nextTask(trackingNumber).getId(),
                DeliveryFailureReason.RECIPIENT_ABSENT);

        Task retry = taskOfType(pendingTasks(trackingNumber), TaskType.DELIVERY);
        Courier retryCourier = seedSpareZoneCourier(retry.getZoneId());
        assign(retry, retryCourier);

        awaitStop(login(retryCourier), trackingNumber, "RECEIVER");
        assertThat(api.courierStops(failedCourierToken, trackingNumber).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    private String createShipment() {
        return api.createShipment(senderToken, WARSAW, KRAKOW).getBody().trackingNumber();
    }

    private String createShipmentWithoutPickupCourier() {
        unstaffedZoneId = taskOfType(awaitTasks(createShipment()), TaskType.PICKUP).getZoneId();
        jdbcTemplate.update("UPDATE couriers SET active = FALSE WHERE zone_id = ?", unstaffedZoneId);
        return createShipment();
    }

    private Courier seedSpareZoneCourier(UUID zoneId) {
        return seedSpare(Courier.builder().courierType(CourierType.ZONE_COURIER).zoneId(zoneId));
    }

    private Courier seedSpare(Courier.CourierBuilder profile) {
        Courier courier = userSeeder.seedSpareCourier(profile);
        spareCouriers.add(courier);
        return courier;
    }

    private void assign(Task task, Courier courier) {
        assertThat(api.assignCourier(adminToken, task.getId(), courier.getId()).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    private void awaitStop(String courierToken, String trackingNumber, String expectedStop) {
        await().atMost(ASYNC_TIMEOUT).untilAsserted(() -> {
            ResponseEntity<String> stops = api.courierStops(courierToken, trackingNumber);
            assertThat(stops.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(JsonPath.<List<String>>read(stops.getBody(), "$[*].stopAddress")).containsExactly(expectedStop);
        });
    }

    private List<Task> awaitTasks(String trackingNumber) {
        await().atMost(ASYNC_TIMEOUT).until(() -> !pendingTasks(trackingNumber).isEmpty());
        return pendingTasks(trackingNumber);
    }

    private List<Task> pendingTasks(String trackingNumber) {
        return taskRepository.findAll().stream()
                .filter(task -> task.getTrackingNumber().equals(trackingNumber))
                .filter(task -> task.getTaskStatus() == TaskStatus.PENDING)
                .toList();
    }

    private Task taskOfType(List<Task> tasks, TaskType type) {
        return tasks.stream().filter(task -> task.getTaskType() == type).findFirst().orElseThrow();
    }

    private String login(Courier courier) {
        return api.login(userSeeder.emailOf(courier), UserSeeder.PASSWORD);
    }
}
