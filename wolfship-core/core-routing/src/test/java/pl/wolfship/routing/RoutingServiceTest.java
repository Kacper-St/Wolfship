package pl.wolfship.routing;

import pl.wolfship.routing.api.dto.RouteResponse;
import pl.wolfship.routing.api.mapper.RoutingMapper;
import pl.wolfship.routing.application.RoutingService;
import pl.wolfship.routing.application.ZoneResolverService;
import pl.wolfship.events.RouteCalculatedEvent;
import pl.wolfship.events.RouteDirection;
import pl.wolfship.routing.application.graph.HubGraphService;
import pl.wolfship.routing.domain.exception.RouteNotFoundException;
import pl.wolfship.routing.domain.model.Hub;
import pl.wolfship.routing.domain.model.ShipmentRoute;
import pl.wolfship.routing.domain.model.Zone;
import pl.wolfship.routing.domain.repository.ShipmentRouteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("RoutingService")
class RoutingServiceTest {

    @Mock private ZoneResolverService zoneResolverService;
    @Mock private HubGraphService hubGraphService;
    @Mock private ShipmentRouteRepository shipmentRouteRepository;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private RoutingMapper routingMapper;

    private RoutingService routingService;

    private final UUID shipmentId = UUID.randomUUID();
    private final UUID sourceHubId = UUID.randomUUID();
    private final UUID targetHubId = UUID.randomUUID();
    private final UUID sourceZoneId = UUID.randomUUID();
    private final UUID targetZoneId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        routingService = new RoutingService(
                zoneResolverService, hubGraphService,
                shipmentRouteRepository, eventPublisher, routingMapper,
                Clock.fixed(Instant.parse("2026-09-27T10:00:00Z"), ZoneOffset.UTC));
    }

    @Nested
    @DisplayName("calculateAndSaveRoute")
    class CalculateAndSaveRoute {

        @Test
        @DisplayName("should resolve zones, find path, save route and publish event")
        void shouldCalculateAndPublish() {
            // given
            Hub sourceHub = mock(Hub.class);
            Hub targetHub = mock(Hub.class);
            when(sourceHub.getId()).thenReturn(sourceHubId);
            when(targetHub.getId()).thenReturn(targetHubId);
            when(sourceHub.getName()).thenReturn("WAW");
            when(targetHub.getName()).thenReturn("KRK");

            Zone sourceZone = mock(Zone.class);
            Zone targetZone = mock(Zone.class);
            when(sourceZone.getHub()).thenReturn(sourceHub);
            when(targetZone.getHub()).thenReturn(targetHub);
            when(sourceZone.getId()).thenReturn(sourceZoneId);
            when(targetZone.getId()).thenReturn(targetZoneId);
            when(sourceZone.getName()).thenReturn("powiat Warszawa");
            when(targetZone.getName()).thenReturn("powiat Kraków");

            List<UUID> hubSequence = List.of(sourceHubId, UUID.randomUUID(), targetHubId);

            when(zoneResolverService.resolveZone(52.21, 21.02)).thenReturn(sourceZone);
            when(zoneResolverService.resolveZone(50.06, 19.94)).thenReturn(targetZone);
            when(hubGraphService.findShortestPath(sourceHubId, targetHubId))
                    .thenReturn(hubSequence);
            when(shipmentRouteRepository.save(any(ShipmentRoute.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // when
            ShipmentRoute result = routingService.calculateAndSaveRoute(
                    shipmentId, "WLF-123", "receiver@test.com",
                    52.21, 21.02, 50.06, 19.94);

            // then
            assertThat(result.getShipmentId()).isEqualTo(shipmentId);
            assertThat(result.getHubSequence()).isEqualTo(hubSequence);

            // then
            verify(zoneResolverService).resolveZone(52.21, 21.02);
            verify(zoneResolverService).resolveZone(50.06, 19.94);

            // then
            verify(hubGraphService).findShortestPath(sourceHubId, targetHubId);

            // then
            ArgumentCaptor<RouteCalculatedEvent> captor =
                    ArgumentCaptor.forClass(RouteCalculatedEvent.class);
            verify(eventPublisher).publishEvent(captor.capture());

            RouteCalculatedEvent event = captor.getValue();
            assertThat(event.shipmentId()).isEqualTo(shipmentId);
            assertThat(event.trackingNumber()).isEqualTo("WLF-123");
            assertThat(event.sourceZoneId()).isEqualTo(sourceZoneId);
            assertThat(event.targetZoneId()).isEqualTo(targetZoneId);
            assertThat(event.sourceHubId()).isEqualTo(sourceHubId);
            assertThat(event.targetHubId()).isEqualTo(targetHubId);
            assertThat(event.hubSequence()).isEqualTo(hubSequence);
            assertThat(event.recipientEmail()).isEqualTo("receiver@test.com");
        }
    }

    @Nested
    @DisplayName("getRouteByShipmentId")
    class GetRoute {

        @Test
        @DisplayName("should return mapped route when found")
        void shouldReturnRouteWhenFound() {
            // given
            ShipmentRoute route = mock(ShipmentRoute.class);
            RouteResponse response = mock(RouteResponse.class);
            when(shipmentRouteRepository.findByShipmentIdAndDirection(shipmentId, RouteDirection.OUTBOUND))
                    .thenReturn(Optional.of(route));
            when(routingMapper.toRouteResponse(route)).thenReturn(response);

            // when
            RouteResponse result = routingService.getRouteByShipmentId(shipmentId);

            // then
            assertThat(result).isEqualTo(response);
        }

        @Test
        @DisplayName("should throw when route not found")
        void shouldThrowWhenNotFound() {
            // given
            when(shipmentRouteRepository.findByShipmentIdAndDirection(shipmentId, RouteDirection.OUTBOUND))
                    .thenReturn(Optional.empty());

            // when & then
            assertThatThrownBy(() -> routingService.getRouteByShipmentId(shipmentId))
                    .isInstanceOf(RouteNotFoundException.class);
        }
    }
}