package pl.wolfship.routing;

import pl.wolfship.routing.application.RoutingService;
import pl.wolfship.events.RouteCalculationFailedEvent;
import pl.wolfship.routing.application.listener.ShipmentCreatedEventListener;
import pl.wolfship.routing.domain.exception.RouteCalculationException;
import pl.wolfship.routing.domain.exception.ZoneNotFoundException;
import pl.wolfship.events.ShipmentCreatedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ShipmentCreatedEventListener")
class ShipmentCreatedEventListenerTest {

    private static final String TRACKING_NUMBER = "WLF-20260927-ABCD1234";
    private static final String RECEIVER_EMAIL = "receiver@test.com";
    private static final double WARSAW_LATITUDE = 52.2297;
    private static final double WARSAW_LONGITUDE = 21.0122;
    private static final double KRAKOW_LATITUDE = 50.0614;
    private static final double KRAKOW_LONGITUDE = 19.9366;

    @Mock
    private RoutingService routingService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private final UUID shipmentId = UUID.randomUUID();

    private ShipmentCreatedEventListener listener;

    @BeforeEach
    void setUp() {
        listener = new ShipmentCreatedEventListener(routingService, eventPublisher);
    }

    private ShipmentCreatedEvent warsawToKrakow() {
        return new ShipmentCreatedEvent(shipmentId, TRACKING_NUMBER, UUID.randomUUID(), RECEIVER_EMAIL,
                KRAKOW_LATITUDE, KRAKOW_LONGITUDE, WARSAW_LATITUDE, WARSAW_LONGITUDE,
                "labels/test-label.pdf");
    }

    private void routingFailsWith(RuntimeException failure) {
        when(routingService.calculateAndSaveRoute(any(), any(), any(),
                anyDouble(), anyDouble(), anyDouble(), anyDouble())).thenThrow(failure);
    }

    @Test
    @DisplayName("calculates route from sender to receiver without publishing failure")
    void calculatesRouteFromSenderToReceiver() {
        listener.onShipmentCreated(warsawToKrakow());

        verify(routingService).calculateAndSaveRoute(shipmentId, TRACKING_NUMBER, RECEIVER_EMAIL,
                WARSAW_LATITUDE, WARSAW_LONGITUDE, KRAKOW_LATITUDE, KRAKOW_LONGITUDE);
        verifyNoInteractions(eventPublisher);
    }

    @Test
    @DisplayName("publishes routing failure when address is outside every zone")
    void publishesFailureWhenZoneNotFound() {
        routingFailsWith(new ZoneNotFoundException("No zone for receiver"));

        listener.onShipmentCreated(warsawToKrakow());

        verify(eventPublisher).publishEvent(new RouteCalculationFailedEvent(shipmentId, TRACKING_NUMBER));
    }

    @Test
    @DisplayName("publishes routing failure when route calculation fails")
    void publishesFailureWhenRouteCalculationFails() {
        routingFailsWith(new RouteCalculationException("No path between hubs"));

        listener.onShipmentCreated(warsawToKrakow());

        verify(eventPublisher).publishEvent(new RouteCalculationFailedEvent(shipmentId, TRACKING_NUMBER));
    }
}
