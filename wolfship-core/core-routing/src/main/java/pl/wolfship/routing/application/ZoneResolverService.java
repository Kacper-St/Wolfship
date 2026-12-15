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

    private static final double MAX_ZONE_DISTANCE_METERS = 200;

    private final ZoneRepository zoneRepository;

    /**
     * Finds the delivery zone nearest to the given point (SRID 4326): the zone containing it, or otherwise
     * the closest zone within {@value #MAX_ZONE_DISTANCE_METERS} metres. The tolerance absorbs geocoding
     * inaccuracy and the simplified zone boundaries, e.g. addresses placed just off the coast or past the border.
     *
     * @param lat latitude in WGS 84
     * @param lon longitude in WGS 84
     * @return the nearest zone, with its hub
     * @throws ZoneNotFoundException if no zone lies within the tolerance
     */
    @Transactional(readOnly = true)
    public Zone resolveZone(double lat, double lon) {
        Zone zone = zoneRepository.findZoneByCoordinates(lon, lat, MAX_ZONE_DISTANCE_METERS)
                .orElseThrow(() -> {
                    log.warn("No zone found for the given coordinates");
                    return new ZoneNotFoundException("No zone found for the given coordinates");
                });

        log.info("Resolved zone: {} ({}), hub: {}", zone.getName(), zone.getTerytCode(), zone.getHub().getName());

        return zone;
    }
}