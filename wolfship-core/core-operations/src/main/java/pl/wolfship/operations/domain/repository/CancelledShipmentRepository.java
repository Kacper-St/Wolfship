package pl.wolfship.operations.domain.repository;

import pl.wolfship.operations.domain.model.CancelledShipment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface CancelledShipmentRepository extends JpaRepository<CancelledShipment, UUID> {
}
