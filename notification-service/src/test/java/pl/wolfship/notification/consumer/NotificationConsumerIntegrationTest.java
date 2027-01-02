package pl.wolfship.notification.consumer;

import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.mapping.DefaultJacksonJavaTypeMapper;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import pl.wolfship.events.DeliveryCodeIssuedEvent;
import pl.wolfship.events.EventTopics;
import pl.wolfship.events.EventTypes;
import pl.wolfship.events.RouteDirection;
import pl.wolfship.events.ShipmentCreatedEvent;
import pl.wolfship.events.ShipmentDelayedEvent;
import pl.wolfship.notification.domain.model.Audience;
import pl.wolfship.notification.domain.model.Notification;
import pl.wolfship.notification.domain.model.NotificationStatus;
import pl.wolfship.notification.domain.repository.NotificationRepository;
import pl.wolfship.notification.support.TestcontainersConfiguration;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@DisplayName("Notification consumer — integration")
class NotificationConsumerIntegrationTest {

    private static final Duration ASYNC_TIMEOUT = Duration.ofSeconds(20);
    private static final Duration QUIET_PERIOD = Duration.ofSeconds(2);
    private static final Duration POLL_TIMEOUT = Duration.ofMillis(200);
    private static final String DEAD_LETTER_TOPIC = EventTopics.SHIPMENT_EVENTS + ".DLT";
    private static final String TRACKING_NUMBER = "WLF-20261214-KAFKA001";
    private static final Instant OCCURRED_AT = Instant.parse("2026-12-14T10:00:00Z");
    private static final double LATITUDE = 52.2297;
    private static final double LONGITUDE = 21.0122;
    private static final String RECEIVER_NAME = "Anna Kowalska";
    private static final String SENDER_CITY = "Kraków";
    private static final String RECEIVER_CITY = "Warszawa";
    private static final LocalDate PROMISED_DELIVERY_DATE = LocalDate.of(2026, 12, 16);

    @MockitoBean private JavaMailSender mailSender;

    @Autowired private KafkaTemplate<Object, Object> kafkaTemplate;
    @Autowired private ConsumerFactory<String, byte[]> consumerFactory;
    @Autowired private JsonMapper jsonMapper;
    @Autowired private NotificationRepository notificationRepository;

    @BeforeEach
    void stubMailSender() {
        when(mailSender.createMimeMessage()).thenAnswer(invocation -> new MimeMessage((Session) null));
    }

    @Test
    @DisplayName("event delivered twice sends one mail")
    void redeliveredEventSendsOneMail() {
        ShipmentCreatedEvent event = shipmentCreated();

        publish(event);
        publish(event);

        await().during(QUIET_PERIOD).atMost(ASYNC_TIMEOUT)
                .until(() -> mailAttemptsTo(event.receiverEmail()) == 1);
        assertThat(notificationOf(event).getStatus()).isEqualTo(NotificationStatus.SENT);
    }

    @Test
    @DisplayName("mail that cannot be prepared goes to the dead letter topic after one attempt")
    void unpreparableMailGoesToDeadLetterTopicAfterOneAttempt() throws MessagingException {
        doThrow(new MailPreparationException("Invalid message")).when(mailSender).send(any(MimeMessage.class));
        ShipmentCreatedEvent event = shipmentCreated();

        publish(event);

        assertThat(awaitDeadLetters(event.shipmentId())).hasSize(1);
        awaitStatus(event, NotificationStatus.FAILED);
        assertThat(mailAttemptsTo(event.receiverEmail())).isEqualTo(1);
        assertThat(notificationOf(event).getAttempts()).isEqualTo(1);
    }

    @Test
    @DisplayName("temporary mail server failure is retried until the mail is sent")
    void temporaryFailureIsRetried() throws MessagingException {
        doThrow(new MailSendException("Mail server unavailable")).doNothing()
                .when(mailSender).send(any(MimeMessage.class));
        ShipmentCreatedEvent event = shipmentCreated();

        publish(event);

        awaitStatus(event, NotificationStatus.SENT);
        assertThat(notificationOf(event).getAttempts()).isEqualTo(2);
        assertThat(mailAttemptsTo(event.receiverEmail())).isEqualTo(2);
    }

    @Test
    @DisplayName("notification failed after retries is sent when its dead letter is replayed")
    void failedNotificationIsSentWhenDeadLetterIsReplayed() throws MessagingException {
        doThrow(new MailSendException("Mail server unavailable")).when(mailSender).send(any(MimeMessage.class));
        ShipmentCreatedEvent event = shipmentCreated();

        publish(event);

        ConsumerRecord<String, byte[]> deadLetter = awaitDeadLetters(event.shipmentId()).getFirst();
        awaitStatus(event, NotificationStatus.FAILED);
        assertThat(notificationOf(event).getLastError())
                .isEqualTo("MailSendException")
                .doesNotContain(event.receiverEmail());

        doNothing().when(mailSender).send(any(MimeMessage.class));
        replay(deadLetter);

        awaitStatus(event, NotificationStatus.SENT);
    }

    @Test
    @DisplayName("delay event delivered twice sends one mail to the receiver and one to the sender")
    void redeliveredDelayEventSendsOneMailToEachSide() {
        ShipmentDelayedEvent event = new ShipmentDelayedEvent(UUID.randomUUID(), OCCURRED_AT, UUID.randomUUID(),
                TRACKING_NUMBER, PROMISED_DELIVERY_DATE, UUID.randomUUID() + "@test.com",
                UUID.randomUUID() + "@test.com");

        publish(EventTopics.SHIPMENT_EVENTS, event.shipmentId(), EventTypes.SHIPMENT_DELAYED, event);
        publish(EventTopics.SHIPMENT_EVENTS, event.shipmentId(), EventTypes.SHIPMENT_DELAYED, event);

        await().during(QUIET_PERIOD).atMost(ASYNC_TIMEOUT).until(() ->
                mailAttemptsTo(event.receiverEmail()) == 1 && mailAttemptsTo(event.senderEmail()) == 1);
        for (Audience audience : Audience.values()) {
            assertThat(notificationRepository.findByEventIdAndAudience(event.eventId(), audience))
                    .hasValueSatisfying(notification ->
                            assertThat(notification.getStatus()).isEqualTo(NotificationStatus.SENT));
        }
    }

    @Test
    @DisplayName("delivery code event delivered twice sends one mail")
    void redeliveredDeliveryCodeSendsOneMail() {
        DeliveryCodeIssuedEvent event = new DeliveryCodeIssuedEvent(UUID.randomUUID(), OCCURRED_AT, UUID.randomUUID(),
                TRACKING_NUMBER, RouteDirection.OUTBOUND, UUID.randomUUID() + "@test.com", "048213",
                LocalDate.of(2026, 12, 14));

        publish(EventTopics.DELIVERY_CODES, event.shipmentId(), EventTypes.DELIVERY_CODE_ISSUED, event);
        publish(EventTopics.DELIVERY_CODES, event.shipmentId(), EventTypes.DELIVERY_CODE_ISSUED, event);

        await().during(QUIET_PERIOD).atMost(ASYNC_TIMEOUT)
                .until(() -> mailAttemptsTo(event.recipientEmail()) == 1);
    }

    private ShipmentCreatedEvent shipmentCreated() {
        return new ShipmentCreatedEvent(UUID.randomUUID(), OCCURRED_AT, UUID.randomUUID(), TRACKING_NUMBER,
                UUID.randomUUID(), UUID.randomUUID() + "@test.com", LATITUDE, LONGITUDE, LATITUDE, LONGITUDE,
                RECEIVER_NAME, SENDER_CITY, RECEIVER_CITY);
    }

    private void publish(ShipmentCreatedEvent event) {
        publish(EventTopics.SHIPMENT_EVENTS, event.shipmentId(), EventTypes.SHIPMENT_CREATED, event);
    }

    private void publish(String topic, UUID shipmentId, String typeId, Object event) {
        ProducerRecord<Object, Object> producerRecord = new ProducerRecord<>(topic,
                shipmentId.toString(), jsonMapper.writeValueAsBytes(event));
        producerRecord.headers().add(DefaultJacksonJavaTypeMapper.DEFAULT_CLASSID_FIELD_NAME,
                typeId.getBytes(StandardCharsets.UTF_8));
        kafkaTemplate.send(producerRecord).join();
    }

    private void replay(ConsumerRecord<String, byte[]> deadLetter) {
        ProducerRecord<Object, Object> producerRecord = new ProducerRecord<>(EventTopics.SHIPMENT_EVENTS, null,
                deadLetter.key(), deadLetter.value(), deadLetter.headers());
        kafkaTemplate.send(producerRecord).join();
    }

    private Notification notificationOf(ShipmentCreatedEvent event) {
        return notificationRepository.findByEventIdAndAudience(event.eventId(), Audience.RECEIVER).orElseThrow();
    }

    private void awaitStatus(ShipmentCreatedEvent event, NotificationStatus status) {
        await().atMost(ASYNC_TIMEOUT).until(() -> notificationRepository
                .findByEventIdAndAudience(event.eventId(), Audience.RECEIVER)
                .filter(notification -> notification.getStatus() == status)
                .isPresent());
    }

    private List<ConsumerRecord<String, byte[]>> awaitDeadLetters(UUID shipmentId) {
        List<ConsumerRecord<String, byte[]>> deadLetters = new ArrayList<>();
        try (Consumer<String, byte[]> consumer = consumerFactory.createConsumer("test-" + UUID.randomUUID(), null)) {
            consumer.subscribe(List.of(DEAD_LETTER_TOPIC));
            await().pollInSameThread().during(QUIET_PERIOD).atMost(ASYNC_TIMEOUT).until(() -> {
                deadLetters.addAll(pollRecordsOf(consumer, shipmentId));
                return !deadLetters.isEmpty();
            });
        }
        return deadLetters;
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
