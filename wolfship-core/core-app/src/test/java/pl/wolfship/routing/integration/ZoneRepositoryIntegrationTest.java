package pl.wolfship.routing.integration;

import pl.wolfship.support.IntegrationTest;
import pl.wolfship.routing.domain.model.Zone;
import pl.wolfship.routing.domain.repository.ZoneRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ZoneRepository — PostGIS integration")
class ZoneRepositoryIntegrationTest extends IntegrationTest {

    private static final double MAX_ZONE_DISTANCE_METERS = 200;

    @Autowired
    private ZoneRepository zoneRepository;

    @Test
    @DisplayName("should resolve zone for coordinates within Poland")
    void shouldResolveZoneForWarsawCoordinates() {
        Optional<Zone> zone = zoneRepository.findZoneByCoordinates(21.0122, 52.2297, MAX_ZONE_DISTANCE_METERS);

        assertThat(zone).isPresent();
        assertThat(zone.get().getHub()).isNotNull();
        assertThat(zone.get().getName()).isNotBlank();
    }

    @Test
    @DisplayName("should resolve zone for Kraków coordinates")
    void shouldResolveZoneForKrakowCoordinates() {
        Optional<Zone> zone = zoneRepository.findZoneByCoordinates(19.9366, 50.0614, MAX_ZONE_DISTANCE_METERS);

        assertThat(zone).isPresent();
        assertThat(zone.get().getHub()).isNotNull();
    }

    @Test
    @DisplayName("should return empty for coordinates outside any zone")
    void shouldReturnEmptyForOceanCoordinates() {
        Optional<Zone> zone = zoneRepository.findZoneByCoordinates(-30.0, 0.0, MAX_ZONE_DISTANCE_METERS);

        assertThat(zone).isEmpty();
    }
}
