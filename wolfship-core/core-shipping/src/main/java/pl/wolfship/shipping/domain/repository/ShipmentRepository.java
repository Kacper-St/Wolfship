package pl.wolfship.shipping.domain.repository;

import pl.wolfship.shipping.domain.model.Shipment;
import pl.wolfship.shipping.domain.model.ShipmentStatus;
import pl.wolfship.shipping.domain.model.valueobject.TrackingNumber;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Repository
public interface ShipmentRepository extends JpaRepository<Shipment, UUID> {

    String LOCK_TIMEOUT_SKIP_LOCKED = "-2";

    Optional<Shipment> findByTrackingNumber(TrackingNumber trackingNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Shipment> findWithLockById(UUID id);

    Page<Shipment> findAllBySenderId(UUID senderId, Pageable pageable);

    Page<Shipment> findAllByStatus(ShipmentStatus status, Pageable pageable);

    Page<Shipment> findAllByDelayedAtIsNotNullAndStatusIn(Set<ShipmentStatus> statuses, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = LOCK_TIMEOUT_SKIP_LOCKED))
    @Query("""
           select s from Shipment s
           where s.promisedDeliveryDate < :today
             and s.delayedAt is null
             and s.status in :trackedStatuses
           order by s.promisedDeliveryDate
           """)
    List<Shipment> findOverdueForUpdate(LocalDate today, Set<ShipmentStatus> trackedStatuses, Limit limit);
}
