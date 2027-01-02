package pl.wolfship.shipping.domain.repository;

import pl.wolfship.shipping.domain.model.ShipmentCourierStop;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ShipmentCourierStopRepository extends JpaRepository<ShipmentCourierStop, UUID> {

    List<ShipmentCourierStop> findAllByShipmentId(UUID shipmentId);

    List<ShipmentCourierStop> findAllByShipmentIdAndCourierUserId(UUID shipmentId, UUID courierUserId);
}
