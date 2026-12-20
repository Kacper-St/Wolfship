package pl.wolfship.shipping.integration;

import pl.wolfship.operations.domain.model.Task;
import pl.wolfship.operations.domain.model.TaskStatus;
import pl.wolfship.operations.domain.model.TaskType;
import pl.wolfship.operations.domain.repository.TaskRepository;
import pl.wolfship.shipping.api.dto.QuoteResponse;
import pl.wolfship.shipping.api.dto.ShipmentResponse;
import pl.wolfship.shipping.domain.model.ShipmentStatus;
import pl.wolfship.support.IntegrationTest;
import pl.wolfship.support.UserSeeder;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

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
    @Autowired private TaskRepository taskRepository;
    @Autowired private Clock clock;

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
            scanAndAwaitStatus(senderToken, trackingNumber, nextTask.get());
            nextTask = nextPendingTask(trackingNumber);
        }

        ShipmentResponse delivered = api.getShipment(senderToken, trackingNumber).getBody();
        assertThat(delivered.status()).isEqualTo(ShipmentStatus.DELIVERED);
        assertThat(delivered.pickedUpAt()).isNotNull();
        assertThat(delivered.deliveredAt()).isNotNull();

        assertPublicHistory(trackingNumber);
    }

    private Optional<Task> nextPendingTask(String trackingNumber) {
        return taskRepository.findFirstByTrackingNumberAndTaskStatusOrderBySequenceOrder(trackingNumber, TaskStatus.PENDING);
    }

    private void scanAndAwaitStatus(String senderToken, String trackingNumber, Task task) {
        String courierToken = api.login(userSeeder.courierEmailForNextTask(trackingNumber), UserSeeder.PASSWORD);

        assertThat(api.scan(courierToken, trackingNumber).getStatusCode()).isEqualTo(HttpStatus.OK);

        ShipmentStatus expected = STATUS_AFTER_SCAN.get(task.getTaskType());
        await().atMost(ASYNC_TIMEOUT).untilAsserted(() ->
                assertThat(api.getShipment(senderToken, trackingNumber).getBody().status()).isEqualTo(expected));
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
