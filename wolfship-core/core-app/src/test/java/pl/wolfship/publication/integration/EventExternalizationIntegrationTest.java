package pl.wolfship.publication.integration;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.support.mapping.DefaultJacksonJavaTypeMapper;
import org.springframework.transaction.support.TransactionTemplate;
import pl.wolfship.events.EventTopics;
import pl.wolfship.events.EventTypes;
import pl.wolfship.events.ShipmentCreatedEvent;
import pl.wolfship.support.IntegrationTest;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static pl.wolfship.support.GeocodingStubs.KRAKOW;
import static pl.wolfship.support.GeocodingStubs.KRAKOW_POINT;
import static pl.wolfship.support.GeocodingStubs.WARSAW;
import static pl.wolfship.support.GeocodingStubs.WARSAW_POINT;

@DisplayName("Event externalization to Kafka — integration")
class EventExternalizationIntegrationTest extends IntegrationTest {

    private static final Duration ASYNC_TIMEOUT = Duration.ofSeconds(20);
    private static final Duration POLL_TIMEOUT = Duration.ofMillis(200);
    private static final String TRACKING_NUMBER = "WLF-20261214-KAFKA001";
    private static final String RECEIVER_NAME = "Anna Kowalska";
    private static final Instant OCCURRED_AT = Instant.parse("2026-12-14T10:00:00Z");

    @Autowired private ApplicationEventPublisher eventPublisher;
    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private ConsumerFactory<String, byte[]> consumerFactory;
    @Autowired private JsonMapper jsonMapper;

    @Test
    @DisplayName("published event reaches the topic keyed by shipment with its logical type")
    void publishedEventReachesTopicKeyedByShipment() {
        ShipmentCreatedEvent event = shipmentCreated();

        transactionTemplate.executeWithoutResult(status -> eventPublisher.publishEvent(event));

        ConsumerRecord<String, byte[]> received = awaitRecord(event.shipmentId());
        assertThat(typeIdOf(received)).isEqualTo(EventTypes.SHIPMENT_CREATED);
        assertThat(jsonMapper.readValue(received.value(), ShipmentCreatedEvent.class)).isEqualTo(event);
    }

    private ShipmentCreatedEvent shipmentCreated() {
        return new ShipmentCreatedEvent(UUID.randomUUID(), OCCURRED_AT, UUID.randomUUID(), TRACKING_NUMBER,
                UUID.randomUUID(), UUID.randomUUID() + "@test.com", KRAKOW_POINT.latitude(), KRAKOW_POINT.longitude(),
                WARSAW_POINT.latitude(), WARSAW_POINT.longitude(), RECEIVER_NAME, WARSAW, KRAKOW);
    }

    private ConsumerRecord<String, byte[]> awaitRecord(UUID shipmentId) {
        List<ConsumerRecord<String, byte[]>> received = new ArrayList<>();
        try (Consumer<String, byte[]> consumer = consumerFactory.createConsumer("test-" + UUID.randomUUID(), null)) {
            consumer.subscribe(List.of(EventTopics.SHIPMENT_EVENTS));
            await().pollInSameThread().atMost(ASYNC_TIMEOUT).until(() -> {
                received.addAll(pollRecordsOf(consumer, shipmentId));
                return !received.isEmpty();
            });
        }
        return received.getFirst();
    }

    private List<ConsumerRecord<String, byte[]>> pollRecordsOf(Consumer<String, byte[]> consumer, UUID shipmentId) {
        List<ConsumerRecord<String, byte[]>> matching = new ArrayList<>();
        for (ConsumerRecord<String, byte[]> polled : consumer.poll(POLL_TIMEOUT)) {
            if (shipmentId.toString().equals(polled.key())) {
                matching.add(polled);
            }
        }
        return matching;
    }

    private String typeIdOf(ConsumerRecord<String, byte[]> consumerRecord) {
        byte[] typeId = consumerRecord.headers().lastHeader(DefaultJacksonJavaTypeMapper.DEFAULT_CLASSID_FIELD_NAME).value();
        return new String(typeId, StandardCharsets.UTF_8);
    }
}
