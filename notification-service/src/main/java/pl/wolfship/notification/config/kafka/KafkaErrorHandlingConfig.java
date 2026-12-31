package pl.wolfship.notification.config.kafka;

import pl.wolfship.notification.application.NotificationAttemptService;
import pl.wolfship.notification.mail.RecipientRejectedException;
import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.mail.MailPreparationException;
import org.springframework.util.backoff.ExponentialBackOff;
import tools.jackson.databind.json.JsonMapper;

@Configuration
public class KafkaErrorHandlingConfig {

    static final String DEAD_LETTER_SUFFIX = ".DLT";

    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaOperations<Object, Object> kafkaOperations,
                                          NotificationAttemptService attemptService,
                                          JsonMapper jsonMapper,
                                          NotificationRetryProperties retry) {
        DeadLetterPublishingRecoverer deadLetterPublisher = new DeadLetterPublishingRecoverer(kafkaOperations,
                (record, exception) -> new TopicPartition(record.topic() + DEAD_LETTER_SUFFIX, record.partition()));
        NotificationFailureRecoverer recoverer =
                new NotificationFailureRecoverer(deadLetterPublisher, attemptService, jsonMapper);

        ExponentialBackOff backOff = new ExponentialBackOff(retry.initialInterval().toMillis(), retry.multiplier());
        backOff.setMaxInterval(retry.maxInterval().toMillis());
        backOff.setMaxElapsedTime(retry.maxElapsedTime().toMillis());

        DefaultErrorHandler errorHandler = new DefaultErrorHandler(recoverer, backOff);
        errorHandler.addNotRetryableExceptions(MailPreparationException.class, RecipientRejectedException.class);
        return errorHandler;
    }
}
