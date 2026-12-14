package pl.wolfship.publication.integration;

import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.support.mapping.DefaultJacksonJavaTypeMapper;
import org.springframework.mail.MailPreparationException;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static pl.wolfship.support.GeocodingStubs.KRAKOW_POINT;
import static pl.wolfship.support.GeocodingStubs.WARSAW_POINT;

@DisplayName("Event externalization to Kafka — integration")
class EventExternalizationIntegrationTest extends IntegrationTest {

    private static final Duration ASYNC_TIMEOUT = Duration.ofSeconds(20);
    private static final Duration QUIET_PERIOD = Duration.ofSeconds(2);
    private static final Duration POLL_TIMEOUT = Duration.ofMillis(200);
    private static final String DEAD_LETTER_TOPIC = EventTopics.SHIPMENT_EVENTS + ".DLT";
    private static final String TRACKING_NUMBER = "WLF-20261214-KAFKA001";
    private static final Instant OCCURRED_AT = Instant.parse("2026-12-14T10:00:00Z");

    @Autowired private ApplicationEventPublisher eventPublisher;
    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private ConsumerFactory<String, byte[]> consumerFactory;
    @Autowired private JsonMapper jsonMapper;

    @Test
    @DisplayName("event published twice reaches the topic twice and sends one mail")
    void redeliveredEventSendsOneMail() {
        ShipmentCreatedEvent event = shipmentCreated();

        publish(event);
        publish(event);

        List<ConsumerRecord<String, byte[]>> records = awaitRecords(EventTopics.SHIPMENT_EVENTS, event.shipmentId(), 2);
        ConsumerRecord<String, byte[]> firstRecord = records.getFirst();
        assertThat(typeIdOf(firstRecord)).isEqualTo(EventTypes.SHIPMENT_CREATED);
        assertThat(jsonMapper.readValue(firstRecord.value(), ShipmentCreatedEvent.class)).isEqualTo(event);
        await().during(QUIET_PERIOD).atMost(ASYNC_TIMEOUT)
                .until(() -> mailAttemptsTo(event.receiverEmail()) == 1);
    }

    @Test
    @DisplayName("mail that cannot be prepared goes to the dead letter topic after one attempt")
    void unpreparableMailGoesToDeadLetterTopicAfterOneAttempt() throws MessagingException {
        doThrow(new MailPreparationException("Invalid message")).when(mailSender).send(any(MimeMessage.class));
        ShipmentCreatedEvent event = shipmentCreated();

        publish(event);

        assertThat(awaitRecords(DEAD_LETTER_TOPIC, event.shipmentId(), 1)).hasSize(1);
        assertThat(mailAttemptsTo(event.receiverEmail())).isEqualTo(1);
    }

    private ShipmentCreatedEvent shipmentCreated() {
        return new ShipmentCreatedEvent(UUID.randomUUID(), OCCURRED_AT, UUID.randomUUID(), TRACKING_NUMBER,
                UUID.randomUUID(), UUID.randomUUID() + "@test.com", KRAKOW_POINT.latitude(), KRAKOW_POINT.longitude(),
                WARSAW_POINT.latitude(), WARSAW_POINT.longitude());
    }

    private void publish(ShipmentCreatedEvent event) {
        transactionTemplate.executeWithoutResult(status -> eventPublisher.publishEvent(event));
    }

    private List<ConsumerRecord<String, byte[]>> awaitRecords(String topic, UUID shipmentId, int expectedCount) {
        List<ConsumerRecord<String, byte[]>> found = new ArrayList<>();
        try (Consumer<String, byte[]> consumer = consumerFactory.createConsumer("test-" + UUID.randomUUID(), null)) {
            consumer.subscribe(List.of(topic));
            await().pollInSameThread().atMost(ASYNC_TIMEOUT).until(() -> {
                for (ConsumerRecord<String, byte[]> received : consumer.poll(POLL_TIMEOUT)) {
                    if (shipmentId.toString().equals(received.key())) {
                        found.add(received);
                    }
                }
                return found.size() >= expectedCount;
            });
        }
        return found;
    }

    private String typeIdOf(ConsumerRecord<String, byte[]> consumerRecord) {
        byte[] typeId = consumerRecord.headers().lastHeader(DefaultJacksonJavaTypeMapper.DEFAULT_CLASSID_FIELD_NAME).value();
        return new String(typeId, StandardCharsets.UTF_8);
    }

    private long mailAttemptsTo(String email) throws MessagingException {
        ArgumentCaptor<MimeMessage> sent = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender, atLeast(0)).send(sent.capture());
        long attempts = 0;
        for (MimeMessage message : sent.getAllValues()) {
            if (message.getRecipients(Message.RecipientType.TO)[0].toString().equals(email)) {
                attempts++;
            }
        }
        return attempts;
    }
}
