package pl.wolfship.routing.domain.repository;

import pl.wolfship.routing.domain.model.Zone;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface ZoneRepository extends JpaRepository<Zone, UUID> {

    @Query(value = """
            SELECT nearest.* FROM (
                SELECT z.* FROM zones z
                ORDER BY z.boundary <-> ST_SetSRID(ST_MakePoint(:lon, :lat), 4326)
                LIMIT 1
            ) nearest
            WHERE ST_DWithin(nearest.boundary::geography,
                ST_SetSRID(ST_MakePoint(:lon, :lat), 4326)::geography,
                :maxDistanceMeters)
            """, nativeQuery = true)
    Optional<Zone> findZoneByCoordinates(double lon, double lat, double maxDistanceMeters);
}