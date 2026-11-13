package pl.wolfship.routing.application;

import pl.wolfship.routing.api.dto.RouteResponse;
import pl.wolfship.routing.domain.model.ShipmentRoute;

import java.util.UUID;

public interface RoutingService {
    ShipmentRoute calculateAndSaveRoute(UUID shipmentId, String trackingNumber, String receiverEmail,
                                        double senderLat, double senderLon, double receiverLat, double receiverLon);
    RouteResponse getRouteByShipmentId(UUID shipmentId);
}