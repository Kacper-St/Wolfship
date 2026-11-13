package pl.wolfship.routing.api.mapper;

import pl.wolfship.routing.api.dto.HubResponse;
import pl.wolfship.routing.api.dto.RouteResponse;
import pl.wolfship.routing.api.dto.ZoneResponse;
import pl.wolfship.routing.domain.model.Hub;
import pl.wolfship.routing.domain.model.ShipmentRoute;
import pl.wolfship.routing.domain.model.Zone;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface RoutingMapper {
    HubResponse toHubResponse(Hub hub);
    ZoneResponse toZoneResponse(Zone zone);
    RouteResponse toRouteResponse(ShipmentRoute route);
}