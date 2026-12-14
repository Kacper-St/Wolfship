package pl.wolfship.routing.application;

import pl.wolfship.routing.api.dto.RouteResponse;
import pl.wolfship.routing.api.mapper.RoutingMapper;
import pl.wolfship.routing.application.graph.HubGraphService;
import pl.wolfship.routing.domain.exception.RouteNotFoundException;
import pl.wolfship.routing.domain.model.ShipmentRoute;
import pl.wolfship.routing.domain.model.Zone;
import pl.wolfship.routing.domain.repository.ShipmentRouteRepository;
import pl.wolfship.events.RouteCalculatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Calculates and stores the route of a shipment through the hub network.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RoutingService {

    private final ZoneResolverService zoneResolverService;
    private final HubGraphService hubGraphService;
    private final ShipmentRouteRepository shipmentRouteRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final RoutingMapper routingMapper;
    private final Clock clock;

    /**
     * Resolves the source and target zones from the coordinates, finds the fastest hub path between their hubs,
     * stores the route and publishes {@link RouteCalculatedEvent}. Runs in its own transaction, so a business
     * failure rolls back only the route and is reported by the caller.
     *
     * @param shipmentId     identifier of the shipment to route
     * @param trackingNumber public tracking number, passed on in the event
     * @param receiverEmail  receiver address, passed on in the event
     * @param senderLat      latitude of the sender address in WGS 84
     * @param senderLon      longitude of the sender address in WGS 84
     * @param receiverLat    latitude of the receiver address in WGS 84
     * @param receiverLon    longitude of the receiver address in WGS 84
     * @return the stored route
     * @throws pl.wolfship.routing.domain.exception.ZoneNotFoundException if an address lies outside every zone
     * @throws pl.wolfship.routing.domain.exception.RouteCalculationException if the hubs are not connected
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public ShipmentRoute calculateAndSaveRoute(UUID shipmentId, String trackingNumber, String receiverEmail,
                                               double senderLat, double senderLon, double receiverLat, double receiverLon) {
        log.info("Calculating route for shipment: {}", shipmentId);

        Zone sourceZone = zoneResolverService.resolveZone(senderLat, senderLon);
        Zone targetZone = zoneResolverService.resolveZone(receiverLat, receiverLon);

        log.info("Source zone: {} → Hub: {}", sourceZone.getName(), sourceZone.getHub().getName());
        log.info("Target zone: {} → Hub: {}", targetZone.getName(), targetZone.getHub().getName());

        List<UUID> hubSequence = hubGraphService.findShortestPath(sourceZone.getHub().getId(), targetZone.getHub().getId()
        );

        ShipmentRoute route = ShipmentRoute.builder()
                .shipmentId(shipmentId)
                .sourceZone(sourceZone)
                .targetZone(targetZone)
                .hubSequence(hubSequence)
                .build();

        ShipmentRoute saved = shipmentRouteRepository.save(route);
        log.info("Route saved for shipment: {}. Hub sequence: {}", shipmentId, hubSequence.size());

        eventPublisher.publishEvent(new RouteCalculatedEvent(
                UUID.randomUUID(),
                Instant.now(clock),
                saved.getShipmentId(),
                trackingNumber,
                sourceZone.getId(),
                targetZone.getId(),
                sourceZone.getHub().getId(),
                targetZone.getHub().getId(),
                hubSequence,
                receiverEmail
        ));

        return saved;
    }

    /**
     * Tells whether the route of a shipment has already been stored, so a repeated delivery
     * of the same event does not calculate it again.
     *
     * @param shipmentId identifier of the shipment
     * @return {@code true} if the shipment already has a route
     */
    @Transactional(readOnly = true)
    public boolean hasRoute(UUID shipmentId) {
        return shipmentRouteRepository.existsByShipmentId(shipmentId);
    }

    /**
     * Returns the stored route of a shipment.
     *
     * @param shipmentId identifier of the shipment
     * @return the route with its zones and hub sequence
     * @throws RouteNotFoundException if the route has not been calculated yet or calculation failed
     */
    @Transactional(readOnly = true)
    public RouteResponse getRouteByShipmentId(UUID shipmentId) {
        log.info("Getting route for shipment: {}", shipmentId);

        ShipmentRoute route = shipmentRouteRepository.findByShipmentId(shipmentId)
                .orElseThrow(() -> new RouteNotFoundException("Route not found for shipment: " + shipmentId));
        return routingMapper.toRouteResponse(route);
    }
}