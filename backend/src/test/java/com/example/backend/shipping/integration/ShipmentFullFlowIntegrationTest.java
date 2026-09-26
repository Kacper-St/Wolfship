package com.example.backend.shipping.integration;

import com.example.backend.operations.domain.model.Task;
import com.example.backend.operations.domain.model.TaskStatus;
import com.example.backend.operations.domain.repository.TaskRepository;
import com.example.backend.routing.domain.repository.ShipmentRouteRepository;
import com.example.backend.shipping.api.dto.ShipmentResponse;
import com.example.backend.support.CourierSeeder;
import com.example.backend.support.IntegrationTest;
import com.example.backend.tracking.domain.repository.TrackingEventRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.Duration;
import java.util.UUID;

import static com.example.backend.support.GeocodingStubs.KRAKOW;
import static com.example.backend.support.GeocodingStubs.WARSAW;
import static com.example.backend.support.GeocodingStubs.WARSAW_POINT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@DisplayName("Shipment full flow — integration")
class ShipmentFullFlowIntegrationTest extends IntegrationTest {

    private static final Duration ASYNC_TIMEOUT = Duration.ofSeconds(10);

    @Autowired private ShipmentRouteRepository shipmentRouteRepository;
    @Autowired private TaskRepository taskRepository;
    @Autowired private TrackingEventRepository trackingEventRepository;
    @Autowired private CourierSeeder courierSeeder;

    private String registerSender() {
        return api.register("sender-" + UUID.randomUUID() + "@test.com");
    }

    @Test
    @DisplayName("creating a shipment triggers routing and task creation")
    void shouldTriggerFullEventChain() {
        String token = registerSender();

        ResponseEntity<ShipmentResponse> response = api.createShipment(token, WARSAW, KRAKOW);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        UUID shipmentId = response.getBody().getId();
        assertThat(shipmentId).isNotNull();

        assertThat(response.getBody().getPrice()).isEqualByComparingTo("20.00");
        assertThat(response.getBody().getCurrency()).isEqualTo("PLN");

        await().atMost(ASYNC_TIMEOUT).untilAsserted(() ->
                assertThat(shipmentRouteRepository.findByShipmentId(shipmentId)).isPresent());

        await().atMost(ASYNC_TIMEOUT).untilAsserted(() ->
                assertThat(taskRepository.findByShipmentIdAndSequenceOrder(shipmentId, 1)).isPresent());
    }

    @Test
    @DisplayName("courier scans pickup task → task completed and tracking event created")
    void shouldCompletePickupScanAndCreateTrackingEvent() {
        // given
        String courierEmail = courierSeeder.seedZoneCourierAt(WARSAW_POINT);
        ShipmentResponse shipment = api.createShipment(registerSender(), WARSAW, KRAKOW).getBody();
        UUID shipmentId = shipment.getId();
        String trackingNumber = shipment.getTrackingNumber();

        await().atMost(ASYNC_TIMEOUT).untilAsserted(() ->
                assertThat(taskRepository.findByShipmentIdAndSequenceOrder(shipmentId, 1)).isPresent());

        // when
        String courierToken = api.login(courierEmail, CourierSeeder.COURIER_PASSWORD);
        ResponseEntity<Void> scanResponse = api.scan(courierToken, trackingNumber);

        // then
        assertThat(scanResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        Task pickupTask = taskRepository.findByShipmentIdAndSequenceOrder(shipmentId, 1).orElseThrow();
        assertThat(pickupTask.getTaskStatus()).isEqualTo(TaskStatus.COMPLETED);

        await().atMost(ASYNC_TIMEOUT).untilAsserted(() ->
                assertThat(trackingEventRepository
                        .findAllByTrackingNumberOrderByCreatedAtDesc(trackingNumber))
                        .isNotEmpty());
    }
}
