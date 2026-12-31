package pl.wolfship.operations.domain.repository;

import pl.wolfship.operations.domain.model.Courier;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CourierRepository extends JpaRepository<Courier, UUID> {
    Optional<Courier> findByUserId(UUID userId);
    boolean existsByUserId(UUID userId);

    @Query("SELECT c FROM Courier c WHERE c.zoneId = :zoneId AND c.active = true " +
            "ORDER BY (SELECT COUNT(t) FROM Task t WHERE t.courier = c " +
            "AND t.taskStatus = 'PENDING') ASC")
    List<Courier> findByZoneIdAndActiveTrueOrderByWorkload(UUID zoneId);

    @Query("SELECT c FROM Courier c WHERE c.sourceHubId = :sourceHubId AND c.targetHubId = :targetHubId " +
            "AND c.active = true " +
            "ORDER BY (SELECT COUNT(t) FROM Task t WHERE t.courier = c " +
            "AND t.taskStatus = 'PENDING') ASC")
    List<Courier> findBySourceHubIdAndTargetHubIdAndActiveTrueOrderByWorkload(UUID sourceHubId, UUID targetHubId);
}