package pl.wolfship.shipping.integration;

import pl.wolfship.operations.domain.model.Task;
import pl.wolfship.operations.domain.model.TaskStatus;
import pl.wolfship.operations.domain.repository.CancelledShipmentRepository;
import pl.wolfship.operations.domain.repository.TaskRepository;
import pl.wolfship.shipping.api.dto.ShipmentResponse;
import pl.wolfship.shipping.domain.model.ShipmentStatus;
import pl.wolfship.support.IntegrationTest;
import pl.wolfship.support.UserSeeder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static pl.wolfship.support.GeocodingStubs.KRAKOW;
import static pl.wolfship.support.GeocodingStubs.WARSAW;
import static pl.wolfship.support.GeocodingStubs.WARSAW_POINT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@DisplayName("Shipment cancellation — integration")
class ShipmentCancellationIntegrationTest extends IntegrationTest {

    private static final Duration ASYNC_TIMEOUT = Duration.ofSeconds(10);
    private static final int FIRST_TASK = 1;

    @Autowired private UserSeeder userSeeder;
    @Autowired private TaskRepository taskRepository;
    @Autowired private CancelledShipmentRepository cancelledShipmentRepository;

    private String ownerToken;
    private String courierToken;

    @BeforeEach
    void setUp() {
        userSeeder.seedCouriers();
        ownerToken = api.register("owner-" + UUID.randomUUID() + "@test.com");
        courierToken = api.login(userSeeder.zoneCourierEmail(WARSAW_POINT), UserSeeder.PASSWORD);
    }

    private ShipmentResponse createShipment() {
        return api.createShipment(ownerToken, WARSAW, KRAKOW).getBody();
    }

    private void awaitTasksCreated(UUID shipmentId) {
        await().atMost(ASYNC_TIMEOUT).until(() ->
                taskRepository.findByShipmentIdAndSequenceOrder(shipmentId, FIRST_TASK).isPresent());
    }

    @Test
    @DisplayName("cancelling fresh shipment records cancellation")
    void cancelsFreshShipment() {
        ShipmentResponse shipment = createShipment();

        assertThat(api.cancel(ownerToken, shipment.trackingNumber()).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        ShipmentResponse cancelled = api.getShipment(ownerToken, shipment.trackingNumber()).getBody();
        assertThat(cancelled.status()).isEqualTo(ShipmentStatus.CANCELLED);
        assertThat(cancelled.cancelledAt()).isNotNull();
        await().atMost(ASYNC_TIMEOUT).until(() -> cancelledShipmentRepository.existsById(shipment.id()));
    }

    @Test
    @DisplayName("cancelling routed shipment cancels all its tasks")
    void cancelsAllTasksOfRoutedShipment() {
        ShipmentResponse shipment = createShipment();
        awaitTasksCreated(shipment.id());

        assertThat(api.cancel(ownerToken, shipment.trackingNumber()).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        await().atMost(ASYNC_TIMEOUT).untilAsserted(() -> {
            assertThat(taskRepository.findAllByShipmentIdAndTaskStatus(shipment.id(), TaskStatus.PENDING)).isEmpty();
            List<Task> cancelledTasks = taskRepository.findAllByShipmentIdAndTaskStatus(shipment.id(), TaskStatus.CANCELLED);
            assertThat(cancelledTasks).isNotEmpty();
        });
    }

    @Test
    @DisplayName("scanning cancelled shipment returns 404")
    void scanningCancelledShipmentIsNotFound() {
        ShipmentResponse shipment = createShipment();
        awaitTasksCreated(shipment.id());
        api.cancel(ownerToken, shipment.trackingNumber());
        await().atMost(ASYNC_TIMEOUT).until(() ->
                taskRepository.findAllByShipmentIdAndTaskStatus(shipment.id(), TaskStatus.PENDING).isEmpty());

        assertThat(api.scan(courierToken, shipment.trackingNumber()).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("scan with blank tracking number returns 400")
    void blankTrackingNumberIsRejected() {
        assertThat(api.scan(courierToken, "").getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }
}
