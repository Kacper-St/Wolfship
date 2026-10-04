package com.example.backend.shipping.integration;

import com.example.backend.operations.domain.model.Task;
import com.example.backend.operations.domain.model.TaskStatus;
import com.example.backend.operations.domain.model.TaskType;
import com.example.backend.operations.domain.repository.TaskRepository;
import com.example.backend.shipping.api.dto.ShipmentResponse;
import com.example.backend.shipping.domain.model.ShipmentStatus;
import com.example.backend.support.IntegrationTest;
import com.example.backend.support.UserSeeder;
import com.jayway.jsonpath.JsonPath;
import jakarta.mail.Message;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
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

import static com.example.backend.support.GeocodingStubs.KRAKOW;
import static com.example.backend.support.GeocodingStubs.WARSAW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;

@DisplayName("Shipment lifecycle — end to end")
class ShipmentLifecycleIntegrationTest extends IntegrationTest {

    private static final Duration ASYNC_TIMEOUT = Duration.ofSeconds(10);
    private static final String RECEIVER_EMAIL = "receiver@test.com";
    private static final String STATUS_MAIL_SUBJECT_PREFIX = "Wolfship — aktualizacja paczki: ";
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
    @DisplayName("shipment travels from Warsaw to Krakow through every courier scan")
    void shipmentIsDeliveredThroughAllScans() throws Exception {
        String senderToken = api.register("sender-" + UUID.randomUUID() + "@test.com");

        ResponseEntity<ShipmentResponse> created = api.createShipment(senderToken, WARSAW, KRAKOW);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String trackingNumber = created.getBody().getTrackingNumber();
        String today = LocalDate.now(clock).format(DateTimeFormatter.BASIC_ISO_DATE);
        assertThat(trackingNumber).matches("WLF-" + today + "-[0-9A-F]{8}");
        assertThat(created.getBody().getPrice()).isEqualByComparingTo("20.00");

        await().atMost(ASYNC_TIMEOUT).until(() -> nextPendingTask(trackingNumber).isPresent());

        Optional<Task> nextTask = nextPendingTask(trackingNumber);
        while (nextTask.isPresent()) {
            scanAndAwaitStatus(senderToken, trackingNumber, nextTask.get());
            nextTask = nextPendingTask(trackingNumber);
        }

        ShipmentResponse delivered = api.getShipment(senderToken, trackingNumber).getBody();
        assertThat(delivered.getStatus()).isEqualTo(ShipmentStatus.DELIVERED);
        assertThat(delivered.getPickedUpAt()).isNotNull();
        assertThat(delivered.getDeliveredAt()).isNotNull();

        assertPublicHistory(trackingNumber);
        assertStatusMailSent(trackingNumber);
    }

    private Optional<Task> nextPendingTask(String trackingNumber) {
        return taskRepository.findFirstByTrackingNumberAndTaskStatusOrderBySequenceOrder(trackingNumber, TaskStatus.PENDING);
    }

    private void scanAndAwaitStatus(String senderToken, String trackingNumber, Task task) {
        String courierToken = api.login(userSeeder.courierEmailForNextTask(trackingNumber), UserSeeder.PASSWORD);

        assertThat(api.scan(courierToken, trackingNumber).getStatusCode()).isEqualTo(HttpStatus.OK);

        ShipmentStatus expected = STATUS_AFTER_SCAN.get(task.getTaskType());
        await().atMost(ASYNC_TIMEOUT).untilAsserted(() ->
                assertThat(api.getShipment(senderToken, trackingNumber).getBody().getStatus()).isEqualTo(expected));
    }

    private void assertPublicHistory(String trackingNumber) {
        await().atMost(ASYNC_TIMEOUT).untilAsserted(() -> {
            ResponseEntity<String> history = api.trackingHistory(trackingNumber);
            assertThat(history.getStatusCode()).isEqualTo(HttpStatus.OK);
            List<String> statuses = JsonPath.read(history.getBody(), "$[*].status");
            assertThat(statuses).contains("OUT_FOR_DELIVERY", "DELIVERED");
            List<Map<String, Object>> entries = JsonPath.read(history.getBody(), "$");
            assertThat(entries).allSatisfy(entry -> assertThat(entry).doesNotContainKeys("id", "shipmentId"));
        });
    }

    private void assertStatusMailSent(String trackingNumber) throws Exception {
        ArgumentCaptor<MimeMessage> sent = ArgumentCaptor.forClass(MimeMessage.class);
        await().atMost(ASYNC_TIMEOUT).untilAsserted(() -> verify(mailSender, atLeastOnce()).send(sent.capture()));

        boolean statusMailToReceiver = false;
        for (MimeMessage message : sent.getAllValues()) {
            boolean toReceiver = message.getRecipients(Message.RecipientType.TO)[0].toString().equals(RECEIVER_EMAIL);
            if (toReceiver && message.getSubject().equals(STATUS_MAIL_SUBJECT_PREFIX + trackingNumber)) {
                statusMailToReceiver = true;
            }
        }
        assertThat(statusMailToReceiver).isTrue();
    }
}
