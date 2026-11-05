package com.example.backend.routing;

import com.example.backend.routing.application.RoutingService;
import com.example.backend.routing.application.event.RouteCalculationFailedEvent;
import com.example.backend.routing.application.listener.ShipmentCreatedEventListener;
import com.example.backend.routing.domain.exception.RouteCalculationException;
import com.example.backend.routing.domain.exception.ZoneNotFoundException;
import com.example.backend.shipping.application.event.ShipmentCreatedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.UUID;

import static com.example.backend.support.GeocodingStubs.KRAKOW_POINT;
import static com.example.backend.support.GeocodingStubs.WARSAW_POINT;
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
                KRAKOW_POINT.latitude(), KRAKOW_POINT.longitude(), WARSAW_POINT.latitude(), WARSAW_POINT.longitude(),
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
                WARSAW_POINT.latitude(), WARSAW_POINT.longitude(), KRAKOW_POINT.latitude(), KRAKOW_POINT.longitude());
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
