package pl.wolfship.routing.application;

import pl.wolfship.routing.api.dto.RouteResponse;
import pl.wolfship.routing.api.mapper.RoutingMapper;
import pl.wolfship.routing.application.graph.HubGraphService;
import pl.wolfship.routing.domain.exception.RouteNotFoundException;
import pl.wolfship.routing.domain.model.ShipmentRoute;
import pl.wolfship.routing.domain.model.Zone;
import pl.wolfship.routing.domain.repository.ShipmentRouteRepository;
import pl.wolfship.events.RouteCalculatedEvent;
import pl.wolfship.events.RouteDirection;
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

        return saveRoute(shipmentId, trackingNumber, RouteDirection.OUTBOUND, sourceZone, targetZone, receiverEmail);
    }

    /**
     * Finds the fastest hub path back from the receiver zone to the sender zone, stores it as the return route and
     * publishes {@link RouteCalculatedEvent}. The zones come from the route to the receiver, so the addresses are
     * not resolved again. The path is calculated instead of reversed, because travel times between two hubs differ
     * by direction.
     *
     * @param shipmentId     identifier of the returned shipment
     * @param trackingNumber public tracking number, passed on in the event
     * @param senderEmail    sender address, passed on in the event
     * @throws RouteNotFoundException if the shipment has no route to the receiver
     * @throws pl.wolfship.routing.domain.exception.RouteCalculationException if the hubs are not connected
     */
    @Transactional
    public void calculateReturnRoute(UUID shipmentId, String trackingNumber, String senderEmail) {
        log.info("Calculating return route for shipment: {}", shipmentId);

        ShipmentRoute outbound = findRoute(shipmentId, RouteDirection.OUTBOUND);

        saveRoute(shipmentId, trackingNumber, RouteDirection.RETURN,
                outbound.getTargetZone(), outbound.getSourceZone(), senderEmail);
    }

    /**
     * Tells whether the route of a shipment in the given direction has already been stored, so a repeated delivery
     * of the same event does not calculate it again.
     *
     * @param shipmentId identifier of the shipment
     * @param direction  direction of the route
     * @return {@code true} if the shipment already has a route in this direction
     */
    @Transactional(readOnly = true)
    public boolean hasRoute(UUID shipmentId, RouteDirection direction) {
        return shipmentRouteRepository.existsByShipmentIdAndDirection(shipmentId, direction);
    }

    /**
     * Returns the stored route of a shipment to its receiver.
     *
     * @param shipmentId identifier of the shipment
     * @return the route with its zones and hub sequence
     * @throws RouteNotFoundException if the route has not been calculated yet or calculation failed
     */
    @Transactional(readOnly = true)
    public RouteResponse getRouteByShipmentId(UUID shipmentId) {
        log.info("Getting route for shipment: {}", shipmentId);

        return routingMapper.toRouteResponse(findRoute(shipmentId, RouteDirection.OUTBOUND));
    }

    private ShipmentRoute findRoute(UUID shipmentId, RouteDirection direction) {
        return shipmentRouteRepository.findByShipmentIdAndDirection(shipmentId, direction)
                .orElseThrow(() -> new RouteNotFoundException("Route not found for shipment: " + shipmentId));
    }

    private ShipmentRoute saveRoute(UUID shipmentId, String trackingNumber, RouteDirection direction,
                                    Zone sourceZone, Zone targetZone, String recipientEmail) {
        UUID sourceHubId = sourceZone.getHub().getId();
        UUID targetHubId = targetZone.getHub().getId();
        List<UUID> hubSequence = hubGraphService.findShortestPath(sourceHubId, targetHubId);

        ShipmentRoute saved = shipmentRouteRepository.save(ShipmentRoute.builder()
                .shipmentId(shipmentId)
                .direction(direction)
                .sourceZone(sourceZone)
                .targetZone(targetZone)
                .hubSequence(hubSequence)
                .build());
        log.info("{} route saved for shipment: {}. Hub sequence: {}", direction, shipmentId, hubSequence.size());

        eventPublisher.publishEvent(new RouteCalculatedEvent(
                UUID.randomUUID(),
                Instant.now(clock),
                shipmentId,
                trackingNumber,
                direction,
                sourceZone.getId(),
                targetZone.getId(),
                sourceHubId,
                targetHubId,
                hubSequence,
                recipientEmail
        ));

        return saved;
    }
}