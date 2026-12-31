package pl.wolfship.operations.domain.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import pl.wolfship.events.RouteDirection;
import pl.wolfship.operations.domain.model.DeliveryAttempt;

import java.util.UUID;

@Repository
public interface DeliveryAttemptRepository extends JpaRepository<DeliveryAttempt, UUID> {

    int countByShipmentIdAndDirection(UUID shipmentId, RouteDirection direction);

    @EntityGraph(attributePaths = "task")
    Page<DeliveryAttempt> findAllByRequiresInterventionTrue(Pageable pageable);
}
