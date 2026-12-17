package pl.wolfship.notification.domain.repository;

import pl.wolfship.notification.domain.model.Audience;
import pl.wolfship.notification.domain.model.Notification;
import pl.wolfship.notification.domain.model.NotificationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    Optional<Notification> findByEventIdAndAudience(UUID eventId, Audience audience);

    List<Notification> findByEventIdAndStatus(UUID eventId, NotificationStatus status);
}
