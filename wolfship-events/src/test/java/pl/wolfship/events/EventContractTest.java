package pl.wolfship.events;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Event contracts")
class EventContractTest {

    private static final String SAMPLE_PATH = "/contracts/%s.v%d.json";

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @ParameterizedTest(name = "{0} v{1}")
    @MethodSource("latestSamples")
    @DisplayName("latest sample deserializes into the current event class")
    void latestSampleDeserializesIntoCurrentEventClass(String eventType, int version, Class<?> eventClass)
            throws IOException {
        Object event = readSample(eventType, version, eventClass);

        assertThat(event).hasNoNullFieldsOrProperties();
    }

    @Test
    @DisplayName("shipment created sample stored before the mail fields still deserializes")
    void shipmentCreatedSampleWithoutMailFieldsStillDeserializes() throws IOException {
        ShipmentCreatedEvent event = readSample(EventTypes.SHIPMENT_CREATED, 1, ShipmentCreatedEvent.class);

        assertThat(event).hasNoNullFieldsOrPropertiesExcept("receiverFullName", "senderCity", "receiverCity");
    }

    @Test
    @DisplayName("delivery code event printed to logs reveals neither the code nor the recipient")
    void deliveryCodeEventHidesSecretsWhenPrinted() throws IOException {
        DeliveryCodeIssuedEvent event = readSample(EventTypes.DELIVERY_CODE_ISSUED, 1, DeliveryCodeIssuedEvent.class);

        assertThat(event.toString()).doesNotContain(event.code(), event.recipientEmail());
    }

    private static Stream<Arguments> latestSamples() {
        return Stream.of(
                Arguments.of(EventTypes.SHIPMENT_CREATED, 2, ShipmentCreatedEvent.class),
                Arguments.of(EventTypes.SHIPMENT_CANCELLED, 1, ShipmentCancelledEvent.class),
                Arguments.of(EventTypes.ROUTE_CALCULATION_FAILED, 1, RouteCalculationFailedEvent.class),
                Arguments.of(EventTypes.SHIPMENT_SCANNED, 3, ShipmentScannedEvent.class),
                Arguments.of(EventTypes.SHIPMENT_DELAYED, 1, ShipmentDelayedEvent.class),
                Arguments.of(EventTypes.DELIVERY_ATTEMPT_FAILED, 1, DeliveryAttemptFailedEvent.class),
                Arguments.of(EventTypes.RETURN_TO_SENDER_INITIATED, 1, ReturnToSenderInitiatedEvent.class),
                Arguments.of(EventTypes.DELIVERY_CODE_ISSUED, 1, DeliveryCodeIssuedEvent.class));
    }

    private <T> T readSample(String eventType, int version, Class<T> eventClass) throws IOException {
        try (InputStream sample = getClass().getResourceAsStream(SAMPLE_PATH.formatted(eventType, version))) {
            assertThat(sample).isNotNull();
            return jsonMapper.readValue(sample, eventClass);
        }
    }
}
