package pl.wolfship.tracking.domain.repository;

import pl.wolfship.tracking.domain.model.TrackingEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface TrackingEventRepository extends JpaRepository<TrackingEvent, UUID> {
    List<TrackingEvent> findAllByTrackingNumberOrderByOccurredAtDesc(String trackingNumber);
    boolean existsBySourceEventId(UUID sourceEventId);
}