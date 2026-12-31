package pl.wolfship.operations.domain.repository;

import pl.wolfship.events.RouteDirection;
import pl.wolfship.operations.domain.model.Task;
import pl.wolfship.operations.domain.model.TaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TaskRepository extends JpaRepository<Task, UUID> {

    @Query("SELECT t FROM Task t " +
           "JOIN FETCH t.courier " +
           "WHERE t.courier.id = :courierId " +
           "AND t.taskStatus = 'PENDING' " +
           "AND (t.scheduledFor IS NULL OR t.scheduledFor <= :today) " +
           "ORDER BY t.sequenceOrder ASC")
    List<Task> findActiveByCourierId(UUID courierId, LocalDate today);

    @Query("SELECT t FROM Task t " +
           "JOIN FETCH t.courier " +
           "WHERE t.shipmentId = :shipmentId " +
           "AND t.taskType IN ('PICKUP', 'DELIVERY') " +
           "AND t.taskStatus NOT IN ('CANCELLED', 'FAILED')")
    List<Task> findStopTasksByShipmentId(UUID shipmentId);

    Optional<Task> findFirstByTrackingNumberAndTaskStatusOrderBySequenceOrder(String trackingNumber, TaskStatus taskStatus);
    List<Task> findAllByCourierIsNullAndTaskStatus(TaskStatus taskStatus);
    Optional<Task> findByShipmentIdAndSequenceOrder(UUID shipmentId, Integer sequenceOrder);
    List<Task> findAllByShipmentIdAndTaskStatus(UUID shipmentId, TaskStatus taskStatus);
    Optional<Task> findFirstByShipmentIdOrderBySequenceOrderDesc(UUID shipmentId);
    boolean existsByShipmentIdAndDirection(UUID shipmentId, RouteDirection direction);

    /**
     * Serializes changes to the tasks of one shipment until the end of the current transaction. Needed because
     * a shipment without tasks has no row in this module that could be locked. A key collision between
     * two shipments only makes one of them wait.
     *
     * @param shipmentId identifier of the shipment
     */
    default void lockShipment(UUID shipmentId) {
        acquireTransactionLock(shipmentId.getMostSignificantBits() ^ shipmentId.getLeastSignificantBits());
    }

    @Query(value = "SELECT 1 FROM pg_advisory_xact_lock(:key)", nativeQuery = true)
    void acquireTransactionLock(long key);
}