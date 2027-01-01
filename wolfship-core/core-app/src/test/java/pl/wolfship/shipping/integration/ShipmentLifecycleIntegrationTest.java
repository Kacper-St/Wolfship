package pl.wolfship.shipping.integration;

import pl.wolfship.events.DeliveryFailureReason;
import pl.wolfship.operations.domain.model.Task;
import pl.wolfship.operations.domain.model.TaskStatus;
import pl.wolfship.operations.domain.model.TaskType;
import pl.wolfship.operations.domain.repository.TaskRepository;
import pl.wolfship.shipping.api.dto.QuoteResponse;
import pl.wolfship.shipping.api.dto.ShipmentResponse;
import pl.wolfship.shipping.domain.model.ShipmentStatus;
import pl.wolfship.support.IntegrationTest;
import pl.wolfship.support.IssuedDeliveryCodes;
import pl.wolfship.support.UserSeeder;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static pl.wolfship.support.GeocodingStubs.KRAKOW;
import static pl.wolfship.support.GeocodingStubs.WARSAW;
import static pl.wolfship.support.GeocodingStubs.WARSAW_POINT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@DisplayName("Shipment lifecycle — end to end")
class ShipmentLifecycleIntegrationTest extends IntegrationTest {

    private static final Duration ASYNC_TIMEOUT = Duration.ofSeconds(10);
    private static final Map<TaskType, ShipmentStatus> STATUS_AFTER_SCAN = Map.of(
            TaskType.PICKUP, ShipmentStatus.PICKED_UP,
            TaskType.HUB_DROPOFF, ShipmentStatus.IN_HUB,
            TaskType.LINE_HAUL, ShipmentStatus.IN_TRANSIT,
            TaskType.HUB_PICKUP, ShipmentStatus.OUT_FOR_DELIVERY,
            TaskType.DELIVERY, ShipmentStatus.DELIVERED);

    @Autowired private UserSeeder userSeeder;
    @Autowired private IssuedDeliveryCodes issuedDeliveryCodes;
    @Autowired private TaskRepository taskRepository;
    @Autowired private Clock clock;
    @Autowired private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void seedCouriers() {
        userSeeder.seedCouriers();
    }

    @Test
    @DisplayName("quoted shipment travels from Warsaw to Krakow through every courier scan")
    void shipmentIsDeliveredThroughAllScans() {
        String senderToken = api.register("sender-" + UUID.randomUUID() + "@test.com");

        ResponseEntity<QuoteResponse> quote = api.quote();
        ResponseEntity<ShipmentResponse> created = api.createShipment(senderToken, WARSAW, KRAKOW);

        assertThat(quote.getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String trackingNumber = created.getBody().trackingNumber();
        String today = LocalDate.now(clock).format(DateTimeFormatter.BASIC_ISO_DATE);
        assertThat(trackingNumber).matches("WLF-" + today + "-[0-9A-F]{8}");
        assertThat(created.getBody().price()).isEqualByComparingTo(quote.getBody().total());
        assertThat(created.getBody().promisedDeliveryDate()).isEqualTo(quote.getBody().promisedDeliveryDate());

        await().atMost(ASYNC_TIMEOUT).until(() -> nextPendingTask(trackingNumber).isPresent());

        Optional<Task> nextTask = nextPendingTask(trackingNumber);
        while (nextTask.isPresent()) {
            scanAndAwaitStatus(senderToken, trackingNumber, STATUS_AFTER_SCAN.get(nextTask.get().getTaskType()));
            nextTask = nextPendingTask(trackingNumber);
        }

        ShipmentResponse delivered = api.getShipment(senderToken, trackingNumber).getBody();
        assertThat(delivered.status()).isEqualTo(ShipmentStatus.DELIVERED);
        assertThat(delivered.pickedUpAt()).isNotNull();
        assertThat(delivered.deliveredAt()).isNotNull();

        assertPublicHistory(trackingNumber);
    }

    @Test
    @DisplayName("shipment refused on the second delivery attempt travels back to the sender")
    void undeliveredShipmentReturnsToSender() {
        String senderToken = api.register("sender-" + UUID.randomUUID() + "@test.com");
        String trackingNumber = api.createShipment(senderToken, WARSAW, KRAKOW).getBody().trackingNumber();
        await().atMost(ASYNC_TIMEOUT).until(() -> nextPendingTask(trackingNumber).isPresent());

        Task firstDelivery = scanUntilDelivery(senderToken, trackingNumber);
        String otherCourierToken = api.login(userSeeder.zoneCourierEmail(WARSAW_POINT), UserSeeder.PASSWORD);
        assertThat(api.reportFailedAttempt(otherCourierToken, firstDelivery.getId(), DeliveryFailureReason.REFUSED)
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        String courierToken = api.login(userSeeder.courierEmailForNextTask(trackingNumber), UserSeeder.PASSWORD);
        failDelivery(courierToken, firstDelivery, DeliveryFailureReason.RECIPIENT_ABSENT);
        awaitStatus(senderToken, trackingNumber, ShipmentStatus.DELIVERY_FAILED);
        LocalDate nextAttemptDate = nextPendingTask(trackingNumber).orElseThrow().getScheduledFor();
        assertThat(api.scan(courierToken, trackingNumber).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        moveNextAttemptToToday(trackingNumber);
        Task secondDelivery = scanUntilDelivery(senderToken, trackingNumber);
        failDelivery(courierToken, secondDelivery, DeliveryFailureReason.REFUSED);
        awaitStatus(senderToken, trackingNumber, ShipmentStatus.RETURNING_TO_SENDER);

        await().atMost(ASYNC_TIMEOUT).until(() -> nextPendingTask(trackingNumber).isPresent());
        Optional<Task> returnTask = nextPendingTask(trackingNumber);
        while (returnTask.isPresent()) {
            TaskType taskType = returnTask.get().getTaskType();
            assertThat(taskType).isNotEqualTo(TaskType.PICKUP);
            scanAndAwaitStatus(senderToken, trackingNumber, taskType == TaskType.DELIVERY
                    ? ShipmentStatus.RETURNED_TO_SENDER
                    : ShipmentStatus.RETURNING_TO_SENDER);
            returnTask = nextPendingTask(trackingNumber);
        }

        awaitStatus(senderToken, trackingNumber, ShipmentStatus.RETURNED_TO_SENDER);
        assertReturnHistory(trackingNumber, nextAttemptDate);
    }

    private Task scanUntilDelivery(String senderToken, String trackingNumber) {
        Task nextTask = nextPendingTask(trackingNumber).orElseThrow();
        while (nextTask.getTaskType() != TaskType.DELIVERY) {
            scanAndAwaitStatus(senderToken, trackingNumber, STATUS_AFTER_SCAN.get(nextTask.getTaskType()));
            nextTask = nextPendingTask(trackingNumber).orElseThrow();
        }
        return nextTask;
    }

    private void failDelivery(String courierToken, Task delivery, DeliveryFailureReason reason) {
        assertThat(api.reportFailedAttempt(courierToken, delivery.getId(), reason).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
    }

    private void moveNextAttemptToToday(String trackingNumber) {
        jdbcTemplate.update("UPDATE tasks SET scheduled_for = ? WHERE tracking_number = ? AND scheduled_for IS NOT NULL",
                LocalDate.now(clock), trackingNumber);
    }

    private Optional<Task> nextPendingTask(String trackingNumber) {
        return taskRepository.findFirstByTrackingNumberAndTaskStatusOrderBySequenceOrder(trackingNumber, TaskStatus.PENDING);
    }

    private void scanAndAwaitStatus(String senderToken, String trackingNumber, ShipmentStatus expected) {
        String courierToken = api.login(userSeeder.courierEmailForNextTask(trackingNumber), UserSeeder.PASSWORD);

        assertThat(scanNextTask(courierToken, trackingNumber).getStatusCode()).isEqualTo(HttpStatus.OK);

        awaitStatus(senderToken, trackingNumber, expected);
    }

    private ResponseEntity<Void> scanNextTask(String courierToken, String trackingNumber) {
        if (nextPendingTask(trackingNumber).orElseThrow().getTaskType() == TaskType.DELIVERY) {
            return api.scanDelivery(courierToken, trackingNumber, issuedDeliveryCodes.latestFor(trackingNumber));
        }
        return api.scan(courierToken, trackingNumber);
    }

    private void awaitStatus(String senderToken, String trackingNumber, ShipmentStatus expected) {
        await().atMost(ASYNC_TIMEOUT).untilAsserted(() ->
                assertThat(api.getShipment(senderToken, trackingNumber).getBody().status()).isEqualTo(expected));
    }

    private void assertReturnHistory(String trackingNumber, LocalDate nextAttemptDate) {
        String failedAttempt = "Nieudana próba doręczenia: brak odbiorcy. Kolejna próba: "
                + nextAttemptDate.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"));
        await().atMost(ASYNC_TIMEOUT).untilAsserted(() -> {
            List<String> descriptions = JsonPath.read(api.trackingHistory(trackingNumber).getBody(), "$[*].description");
            assertThat(descriptions)
                    .contains(failedAttempt)
                    .anySatisfy(description -> assertThat(description).startsWith("Zwrot do nadawcy: "));
        });
    }

    private void assertPublicHistory(String trackingNumber) {
        await().atMost(ASYNC_TIMEOUT).untilAsserted(() -> {
            ResponseEntity<String> history = api.trackingHistory(trackingNumber);
            assertThat(history.getStatusCode()).isEqualTo(HttpStatus.OK);
            List<String> statuses = JsonPath.read(history.getBody(), "$[*].status");
            assertThat(statuses).contains("OUT_FOR_DELIVERY", "DELIVERED");
            List<Map<String, Object>> entries = JsonPath.read(history.getBody(), "$");
            assertThat(entries).allSatisfy(entry -> assertThat(entry).doesNotContainKeys("id", "shipmentId"));
            assertThat(entries)
                    .filteredOn(entry -> "DELIVERED".equals(entry.get("status")))
                    .extracting(entry -> entry.get("description"))
                    .containsExactly("Paczka doręczona");
        });
    }
}
