package pl.wolfship.publication.integration;

import pl.wolfship.events.ShipmentCancelledEvent;
import pl.wolfship.support.IntegrationTest;
import pl.wolfship.tracking.application.TrackingService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@DisplayName("Failed event publication resubmission — integration")
class FailedPublicationResubmissionIntegrationTest extends IntegrationTest {

    private static final Duration ASYNC_TIMEOUT = Duration.ofSeconds(10);
    private static final String TRACKING_NUMBER = "WLF-20261211-RESUB001";
    private static final String RECEIVER_EMAIL = "receiver@test.com";
    private static final Instant OCCURRED_AT = Instant.parse("2026-12-11T10:00:00Z");

    @MockitoSpyBean private TrackingService trackingService;
    @Autowired private ApplicationEventPublisher eventPublisher;
    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("listener that fails once completes on resubmission without a duplicate")
    void failedListenerSucceedsOnResubmissionWithoutDuplicate() {
        doThrow(new IllegalStateException("Database unavailable"))
                .doCallRealMethod()
                .when(trackingService).recordEvent(any());
        UUID shipmentId = UUID.randomUUID();

        transactionTemplate.executeWithoutResult(status -> eventPublisher.publishEvent(
                new ShipmentCancelledEvent(UUID.randomUUID(), OCCURRED_AT, shipmentId, TRACKING_NUMBER, RECEIVER_EMAIL)));

        await().atMost(ASYNC_TIMEOUT).until(() -> unfinishedPublications(shipmentId) == 0);
        verify(trackingService, times(2)).recordEvent(any());
        assertThat(trackingEntries(shipmentId)).isEqualTo(1);
    }

    private int unfinishedPublications(UUID shipmentId) {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM event_publication WHERE serialized_event LIKE ?",
                Integer.class, "%" + shipmentId + "%");
    }

    private int trackingEntries(UUID shipmentId) {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM tracking_events WHERE shipment_id = ?",
                Integer.class, shipmentId);
    }
}
