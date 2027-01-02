package pl.wolfship.notification.config.kafka;

import pl.wolfship.events.DeliveryAttemptFailedEvent;
import pl.wolfship.events.DeliveryCodeIssuedEvent;
import pl.wolfship.events.EventTypes;
import pl.wolfship.events.ReturnToSenderInitiatedEvent;
import pl.wolfship.events.RouteCalculationFailedEvent;
import pl.wolfship.events.ShipmentCancelledEvent;
import pl.wolfship.events.ShipmentCreatedEvent;
import pl.wolfship.events.ShipmentDelayedEvent;
import pl.wolfship.events.ShipmentScannedEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.support.converter.ByteArrayJacksonJsonMessageConverter;
import org.springframework.kafka.support.mapping.DefaultJacksonJavaTypeMapper;
import org.springframework.kafka.support.mapping.JacksonJavaTypeMapper.TypePrecedence;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

@Configuration
public class KafkaMessageConverterConfig {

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
    ByteArrayJacksonJsonMessageConverter kafkaMessageConverter(JsonMapper jsonMapper) {
        DefaultJacksonJavaTypeMapper typeMapper = new DefaultJacksonJavaTypeMapper();
        typeMapper.setIdClassMapping(EVENT_TYPES);
        typeMapper.setTypePrecedence(TypePrecedence.TYPE_ID);

        ByteArrayJacksonJsonMessageConverter converter = new ByteArrayJacksonJsonMessageConverter(jsonMapper);
        converter.setTypeMapper(typeMapper);
        return converter;
    }
}
