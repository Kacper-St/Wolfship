package pl.wolfship.routing.application;

import pl.wolfship.routing.domain.model.Zone;

public interface ZoneResolverService {
    Zone resolveZone(double lat, double lon);
}