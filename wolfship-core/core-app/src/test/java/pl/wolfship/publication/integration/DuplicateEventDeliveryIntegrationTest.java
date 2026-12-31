package pl.wolfship.publication.integration;

import pl.wolfship.events.RouteCalculatedEvent;
import pl.wolfship.events.RouteDirection;
import pl.wolfship.events.ShipmentCreatedEvent;
import pl.wolfship.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

import static pl.wolfship.support.GeocodingStubs.KRAKOW;
import static pl.wolfship.support.GeocodingStubs.KRAKOW_POINT;
import static pl.wolfship.support.GeocodingStubs.WARSAW;
import static pl.wolfship.support.GeocodingStubs.WARSAW_POINT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@DisplayName("Duplicate event delivery — integration")
class DuplicateEventDeliveryIntegrationTest extends IntegrationTest {

    private static final Duration ASYNC_TIMEOUT = Duration.ofSeconds(10);
    private static final String TRACKING_NUMBER = "WLF-20261211-ABCD1234";
    private static final String RECEIVER_EMAIL = "receiver@test.com";
    private static final String RECEIVER_NAME = "Anna Kowalska";
    private static final Instant OCCURRED_AT = Instant.parse("2026-12-11T10:00:00Z");

    @Autowired private ApplicationEventPublisher eventPublisher;
    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private JdbcTemplate jdbcTemplate;

    @ParameterizedTest
    @EnumSource(DuplicatedEffect.class)
    @DisplayName("repeated delivery of the same event creates no second effect")
    void repeatedDeliveryCreatesNoSecondEffect(DuplicatedEffect effect) {
        UUID shipmentId = UUID.randomUUID();
        Object event = effect.eventFactory.apply(shipmentId);

        deliver(event, shipmentId);
        int effectsAfterFirstDelivery = countEffects(effect, shipmentId);
        deliver(event, shipmentId);

        assertThat(effectsAfterFirstDelivery).isPositive();
        assertThat(countEffects(effect, shipmentId)).isEqualTo(effectsAfterFirstDelivery);
    }

    private void deliver(Object event, UUID shipmentId) {
        transactionTemplate.executeWithoutResult(status -> eventPublisher.publishEvent(event));
        await().atMost(ASYNC_TIMEOUT).until(() -> unfinishedPublications(shipmentId) == 0);
    }

    private int unfinishedPublications(UUID shipmentId) {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM event_publication WHERE serialized_event LIKE ?",
                Integer.class, "%" + shipmentId + "%");
    }

    private int countEffects(DuplicatedEffect effect, UUID shipmentId) {
        return jdbcTemplate.queryForObject(effect.countQuery, Integer.class, shipmentId);
    }

    private static ShipmentCreatedEvent shipmentCreated(UUID shipmentId) {
        return new ShipmentCreatedEvent(UUID.randomUUID(), OCCURRED_AT, shipmentId, TRACKING_NUMBER,
                UUID.randomUUID(), RECEIVER_EMAIL, KRAKOW_POINT.latitude(), KRAKOW_POINT.longitude(),
                WARSAW_POINT.latitude(), WARSAW_POINT.longitude(), RECEIVER_NAME, WARSAW, KRAKOW);
    }

    private static RouteCalculatedEvent routeCalculated(UUID shipmentId) {
        UUID hubId = UUID.randomUUID();
        return new RouteCalculatedEvent(UUID.randomUUID(), OCCURRED_AT, shipmentId, TRACKING_NUMBER, RouteDirection.OUTBOUND,
                UUID.randomUUID(), UUID.randomUUID(), hubId, hubId, List.of(hubId), RECEIVER_EMAIL);
    }

    enum DuplicatedEffect {
        ROUTE("SELECT count(*) FROM shipment_routes WHERE shipment_id = ?",
                DuplicateEventDeliveryIntegrationTest::shipmentCreated),
        COURIER_TASKS("SELECT count(*) FROM tasks WHERE shipment_id = ?",
                DuplicateEventDeliveryIntegrationTest::routeCalculated),
        TRACKING_ENTRY("SELECT count(*) FROM tracking_events WHERE shipment_id = ?",
                DuplicateEventDeliveryIntegrationTest::shipmentCreated);

        private final String countQuery;
        private final Function<UUID, Object> eventFactory;

        DuplicatedEffect(String countQuery, Function<UUID, Object> eventFactory) {
            this.countQuery = countQuery;
            this.eventFactory = eventFactory;
        }
    }
}
