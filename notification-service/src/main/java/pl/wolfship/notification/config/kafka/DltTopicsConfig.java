package pl.wolfship.notification.config.kafka;

import pl.wolfship.events.EventTopics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class DltTopicsConfig {

    private static final int TOPIC_PARTITIONS = 3;
    private static final int TOPIC_REPLICAS = 1;

    @Bean
    NewTopic shipmentEventsDeadLetterTopic() {
        return deadLetterTopic(EventTopics.SHIPMENT_EVENTS);
    }

    @Bean
    NewTopic operationsEventsDeadLetterTopic() {
        return deadLetterTopic(EventTopics.OPERATIONS_EVENTS);
    }

    private static NewTopic deadLetterTopic(String topic) {
        return TopicBuilder.name(topic + KafkaErrorHandlingConfig.DEAD_LETTER_SUFFIX)
                .partitions(TOPIC_PARTITIONS)
                .replicas(TOPIC_REPLICAS)
                .build();
    }
}
