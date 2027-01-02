package pl.wolfship.notification.config.kafka;

import pl.wolfship.events.EventTopics;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.config.TopicConfig;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

import java.time.Duration;
import java.util.Map;

@Configuration
public class DltTopicsConfig {

    private static final int TOPIC_PARTITIONS = 3;
    private static final int TOPIC_REPLICAS = 1;
    private static final Duration DELIVERY_CODES_RETENTION = Duration.ofDays(2);
    private static final Duration DELIVERY_CODES_SEGMENT = Duration.ofDays(1);

    @Bean
    NewTopic shipmentEventsDeadLetterTopic() {
        return deadLetterTopic(EventTopics.SHIPMENT_EVENTS).build();
    }

    @Bean
    NewTopic operationsEventsDeadLetterTopic() {
        return deadLetterTopic(EventTopics.OPERATIONS_EVENTS).build();
    }

    @Bean
    NewTopic deliveryCodesDeadLetterTopic() {
        return deadLetterTopic(EventTopics.DELIVERY_CODES)
                .configs(Map.of(
                        TopicConfig.RETENTION_MS_CONFIG, String.valueOf(DELIVERY_CODES_RETENTION.toMillis()),
                        TopicConfig.SEGMENT_MS_CONFIG, String.valueOf(DELIVERY_CODES_SEGMENT.toMillis())))
                .build();
    }

    private static TopicBuilder deadLetterTopic(String topic) {
        return TopicBuilder.name(topic + KafkaErrorHandlingConfig.DEAD_LETTER_SUFFIX)
                .partitions(TOPIC_PARTITIONS)
                .replicas(TOPIC_REPLICAS);
    }
}
