package pl.wolfship.events;

import org.junit.jupiter.api.DisplayName;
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

    private static final String SAMPLE_PATH = "/contracts/%s.v1.json";

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @ParameterizedTest(name = "{0}")
    @MethodSource("externalizedEvents")
    @DisplayName("stored sample deserializes into the current event class")
    void storedSampleDeserializesIntoCurrentEventClass(String eventType, Class<?> eventClass) throws IOException {
        try (InputStream sample = getClass().getResourceAsStream(SAMPLE_PATH.formatted(eventType))) {
            assertThat(sample).isNotNull();

            Object event = jsonMapper.readValue(sample, eventClass);

            assertThat(event).hasNoNullFieldsOrProperties();
        }
    }

    private static Stream<Arguments> externalizedEvents() {
        return Stream.of(
                Arguments.of(EventTypes.SHIPMENT_CREATED, ShipmentCreatedEvent.class),
                Arguments.of(EventTypes.SHIPMENT_CANCELLED, ShipmentCancelledEvent.class),
                Arguments.of(EventTypes.ROUTE_CALCULATION_FAILED, RouteCalculationFailedEvent.class),
                Arguments.of(EventTypes.SHIPMENT_SCANNED, ShipmentScannedEvent.class));
    }
}
