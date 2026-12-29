package pl.wolfship.notification.config.kafka;

import pl.wolfship.notification.application.NotificationAttemptService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.listener.ConsumerRecordRecoverer;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.Optional;
import java.util.UUID;

/**
 * Ends delivery of a record whose retries ran out or whose failure is permanent. The record is published to the
 * dead letter topic first and only then are its notifications marked failed, so a failed notification always has
 * a record to replay. A record that cannot be read has no notification and only goes to the dead letter topic.
 */
@Slf4j
@RequiredArgsConstructor
class NotificationFailureRecoverer implements ConsumerRecordRecoverer {

    private static final String EVENT_ID_FIELD = "eventId";

    private final DeadLetterPublishingRecoverer deadLetterPublisher;
    private final NotificationAttemptService attemptService;
    private final JsonMapper jsonMapper;

    @Override
    public void accept(ConsumerRecord<?, ?> consumerRecord, Exception exception) {
        deadLetterPublisher.accept(consumerRecord, exception);
        eventIdOf(consumerRecord).ifPresent(attemptService::markFailed);
    }

    private Optional<UUID> eventIdOf(ConsumerRecord<?, ?> consumerRecord) {
        if (!(consumerRecord.value() instanceof byte[] value)) {
            return Optional.empty();
        }
        try {
            JsonNode eventId = jsonMapper.readTree(value).get(EVENT_ID_FIELD);
            return eventId == null ? Optional.empty() : Optional.of(UUID.fromString(eventId.asString()));
        } catch (JacksonException | IllegalArgumentException e) {
            log.warn("Dead letter record without readable event id on {}", consumerRecord.topic());
            return Optional.empty();
        }
    }
}
