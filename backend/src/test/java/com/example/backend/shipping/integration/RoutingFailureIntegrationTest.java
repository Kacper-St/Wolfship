package com.example.backend.shipping.integration;

import com.example.backend.shipping.domain.model.ShipmentStatus;
import com.example.backend.support.IntegrationTest;
import com.example.backend.support.UserSeeder;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static com.example.backend.support.GeocodingStubs.BERLIN;
import static com.example.backend.support.GeocodingStubs.WARSAW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@DisplayName("Routing failure — integration")
class RoutingFailureIntegrationTest extends IntegrationTest {

    private static final Duration ASYNC_TIMEOUT = Duration.ofSeconds(10);

    @Autowired private UserSeeder userSeeder;

    private String ownerToken;
    private String trackingNumber;

    @BeforeEach
    void createShipmentOutsideNetwork() {
        ownerToken = api.register("owner-" + UUID.randomUUID() + "@test.com");
        trackingNumber = api.createShipment(ownerToken, WARSAW, BERLIN).getBody().getTrackingNumber();
        await().atMost(ASYNC_TIMEOUT).until(() ->
                api.getShipment(ownerToken, trackingNumber).getBody().getStatus() == ShipmentStatus.ROUTING_FAILED);
    }

    @Test
    @DisplayName("routing failure is recorded in public history")
    void failureIsInHistory() {
        await().atMost(ASYNC_TIMEOUT).untilAsserted(() -> {
            List<String> statuses = JsonPath.read(api.trackingHistory(trackingNumber).getBody(), "$[*].status");
            assertThat(statuses).contains("ROUTING_FAILED");
        });
    }

    @Test
    @DisplayName("admin sees shipment on routing failures list")
    void adminSeesRoutingFailure() {
        userSeeder.seedAdmin();
        String adminToken = api.login(UserSeeder.ADMIN_EMAIL, UserSeeder.PASSWORD);

        ResponseEntity<String> failures = api.routingFailures(adminToken);

        assertThat(failures.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<String> trackingNumbers = JsonPath.read(failures.getBody(), "$.content[*].trackingNumber");
        assertThat(trackingNumbers).contains(trackingNumber);
    }

    @Test
    @DisplayName("user cannot see routing failures list")
    void userCannotSeeRoutingFailures() {
        assertThat(api.routingFailures(ownerToken).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("owner cancels shipment that failed routing")
    void ownerCancelsFailedShipment() {
        assertThat(api.cancel(ownerToken, trackingNumber).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    }
}
