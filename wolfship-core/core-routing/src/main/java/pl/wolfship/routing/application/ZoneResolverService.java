package pl.wolfship.routing.application;

import pl.wolfship.routing.domain.exception.ZoneNotFoundException;
import pl.wolfship.routing.domain.model.Zone;
import pl.wolfship.routing.domain.repository.ZoneRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ZoneResolverService {

    private final ZoneRepository zoneRepository;

    /**
     * Finds the delivery zone whose boundary contains the given point (PostGIS {@code ST_Contains}, SRID 4326).
     *
     * @param lat latitude in WGS 84
     * @param lon longitude in WGS 84
     * @return the zone containing the point, with its hub
     * @throws ZoneNotFoundException if the point lies outside every zone
     */
    @Transactional(readOnly = true)
    public Zone resolveZone(double lat, double lon) {
        log.info("Resolving zone for coordinates: lat={}, lon={}", lat, lon);

        Zone zone = zoneRepository.findZoneByCoordinates(lon, lat)
                .orElseThrow(() -> {
                    log.warn("No zone found for coordinates: lat={}, lon={}", lat, lon);
                    return new ZoneNotFoundException("No zone found for coordinates: lat=" + lat + ", lon=" + lon);
                });

        log.info("Resolved zone: {} ({}), hub: {}", zone.getName(), zone.getTerytCode(), zone.getHub().getName());

        return zone;
    }
}