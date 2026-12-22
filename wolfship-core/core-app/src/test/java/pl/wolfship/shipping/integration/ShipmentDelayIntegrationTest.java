package pl.wolfship.shipping.integration;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import pl.wolfship.events.ShipmentDelayedEvent;
import pl.wolfship.shipping.api.dto.ShipmentResponse;
import pl.wolfship.shipping.application.sla.ShipmentDelayService;
import pl.wolfship.support.IntegrationTest;
import pl.wolfship.support.UserSeeder;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static pl.wolfship.support.GeocodingStubs.KRAKOW;
import static pl.wolfship.support.GeocodingStubs.WARSAW;

@RecordApplicationEvents
@DisplayName("Shipment delay detection — integration")
class ShipmentDelayIntegrationTest extends IntegrationTest {

    private static final LocalDate PAST_PROMISE = LocalDate.of(2026, 1, 5);
    private static final Duration ASYNC_TIMEOUT = Duration.ofSeconds(10);

    @Autowired private UserSeeder userSeeder;
    @Autowired private ShipmentDelayService shipmentDelayService;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private ApplicationEvents applicationEvents;

    @Test
    @DisplayName("marks overdue active shipment once, skips cancelled one, lists it for admin and shows it in tracking")
    void marksOverdueActiveShipmentOnce() {
        String ownerToken = api.register("owner-" + UUID.randomUUID() + "@test.com");
        ShipmentResponse active = api.createShipment(ownerToken, WARSAW, KRAKOW).getBody();
        ShipmentResponse cancelled = api.createShipment(ownerToken, WARSAW, KRAKOW).getBody();
        api.cancel(ownerToken, cancelled.trackingNumber());
        movePromiseToPast(active);
        movePromiseToPast(cancelled);

        shipmentDelayService.markOverdueShipments();
        shipmentDelayService.markOverdueShipments();

        assertThat(delayEventsFor(Set.of(active.trackingNumber(), cancelled.trackingNumber())))
                .containsExactly(active.trackingNumber());
        userSeeder.seedAdmin();
        String adminToken = api.login(UserSeeder.ADMIN_EMAIL, UserSeeder.PASSWORD);
        assertThat(api.delayedShipments(adminToken).getBody())
                .contains(active.trackingNumber())
                .doesNotContain(cancelled.trackingNumber());
        await().atMost(ASYNC_TIMEOUT).untilAsserted(() -> {
            List<String> statuses = JsonPath.read(api.trackingHistory(active.trackingNumber()).getBody(), "$[*].status");
            assertThat(statuses).contains("DELAYED");
        });
    }

    private void movePromiseToPast(ShipmentResponse shipment) {
        jdbcTemplate.update("UPDATE shipments SET promised_delivery_date = ? WHERE id = ?",
                PAST_PROMISE, shipment.id());
    }

    private List<String> delayEventsFor(Set<String> trackingNumbers) {
        return applicationEvents.stream(ShipmentDelayedEvent.class)
                .map(ShipmentDelayedEvent::trackingNumber)
                .filter(trackingNumbers::contains)
                .toList();
    }
}
