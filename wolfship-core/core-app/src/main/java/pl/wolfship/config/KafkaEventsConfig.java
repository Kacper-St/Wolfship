package pl.wolfship.config;

import pl.wolfship.events.DeliveryAttemptFailedEvent;
import pl.wolfship.events.DeliveryCodeIssuedEvent;
import pl.wolfship.events.EventTopics;
import pl.wolfship.events.EventTypes;
import pl.wolfship.events.ReturnToSenderInitiatedEvent;
import pl.wolfship.events.RouteCalculationFailedEvent;
import pl.wolfship.events.ShipmentCancelledEvent;
import pl.wolfship.events.ShipmentCreatedEvent;
import pl.wolfship.events.ShipmentDelayedEvent;
import pl.wolfship.events.ShipmentScannedEvent;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.config.TopicConfig;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.support.converter.ByteArrayJacksonJsonMessageConverter;
import org.springframework.kafka.support.mapping.DefaultJacksonJavaTypeMapper;
import org.springframework.kafka.support.mapping.JacksonJavaTypeMapper.TypePrecedence;
import org.springframework.modulith.events.EventExternalizationConfiguration;
import org.springframework.modulith.events.RoutingTarget;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

@Configuration
public class KafkaEventsConfig {

    private static final int TOPIC_PARTITIONS = 3;
    private static final int TOPIC_REPLICAS = 1;
    private static final Duration DELIVERY_CODES_RETENTION = Duration.ofDays(2);
    private static final Duration DELIVERY_CODES_SEGMENT = Duration.ofDays(1);

    private static final Map<String, Class<?>> EVENT_TYPES = Map.of(
            EventTypes.SHIPMENT_CREATED, ShipmentCreatedEvent.class,
            EventTypes.SHIPMENT_CANCELLED, ShipmentCancelledEvent.class,
            EventTypes.ROUTE_CALCULATION_FAILED, RouteCalculationFailedEvent.class,
            EventTypes.SHIPMENT_SCANNED, ShipmentScannedEvent.class,
            EventTypes.SHIPMENT_DELAYED, ShipmentDelayedEvent.class,
            EventTypes.DELIVERY_ATTEMPT_FAILED, DeliveryAttemptFailedEvent.class,
            EventTypes.RETURN_TO_SENDER_INITIATED, ReturnToSenderInitiatedEvent.class,
            EventTypes.DELIVERY_CODE_ISSUED, DeliveryCodeIssuedEvent.class
    );

    @Bean
    EventExternalizationConfiguration eventExternalizationConfiguration() {
        return EventExternalizationConfiguration.externalizing()
                .select(event -> EVENT_TYPES.containsValue(event.getClass()))
                .route(ShipmentCreatedEvent.class, event -> toTopic(EventTopics.SHIPMENT_EVENTS, event.shipmentId()))
                .route(ShipmentCancelledEvent.class, event -> toTopic(EventTopics.SHIPMENT_EVENTS, event.shipmentId()))
                .route(RouteCalculationFailedEvent.class,
                        event -> toTopic(EventTopics.SHIPMENT_EVENTS, event.shipmentId()))
                .route(ShipmentDelayedEvent.class, event -> toTopic(EventTopics.SHIPMENT_EVENTS, event.shipmentId()))
                .route(ReturnToSenderInitiatedEvent.class,
                        event -> toTopic(EventTopics.SHIPMENT_EVENTS, event.shipmentId()))
                .route(ShipmentScannedEvent.class, event -> toTopic(EventTopics.OPERATIONS_EVENTS, event.shipmentId()))
                .route(DeliveryAttemptFailedEvent.class,
                        event -> toTopic(EventTopics.OPERATIONS_EVENTS, event.shipmentId()))
                .route(DeliveryCodeIssuedEvent.class,
                        event -> toTopic(EventTopics.DELIVERY_CODES, event.shipmentId()))
                .build();
    }

    @Bean
    ByteArrayJacksonJsonMessageConverter kafkaMessageConverter(JsonMapper jsonMapper) {
        DefaultJacksonJavaTypeMapper typeMapper = new DefaultJacksonJavaTypeMapper();
        typeMapper.setIdClassMapping(EVENT_TYPES);
        typeMapper.setTypePrecedence(TypePrecedence.TYPE_ID);

        ByteArrayJacksonJsonMessageConverter converter = new ByteArrayJacksonJsonMessageConverter(jsonMapper);
        converter.setTypeMapper(typeMapper);
        return converter;
    }

    @Bean
    NewTopic shipmentEventsTopic() {
        return topic(EventTopics.SHIPMENT_EVENTS);
    }

    @Bean
    NewTopic operationsEventsTopic() {
        return topic(EventTopics.OPERATIONS_EVENTS);
    }

    @Bean
    NewTopic deliveryCodesTopic() {
        return TopicBuilder.name(EventTopics.DELIVERY_CODES)
                .partitions(TOPIC_PARTITIONS)
                .replicas(TOPIC_REPLICAS)
                .config(TopicConfig.RETENTION_MS_CONFIG, String.valueOf(DELIVERY_CODES_RETENTION.toMillis()))
                .config(TopicConfig.SEGMENT_MS_CONFIG, String.valueOf(DELIVERY_CODES_SEGMENT.toMillis()))
                .build();
    }

    private static RoutingTarget toTopic(String topic, UUID shipmentId) {
        return RoutingTarget.forTarget(topic).andKey(shipmentId.toString());
    }

    private static NewTopic topic(String name) {
        return TopicBuilder.name(name).partitions(TOPIC_PARTITIONS).replicas(TOPIC_REPLICAS).build();
    }
}
