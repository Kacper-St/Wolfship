package pl.wolfship.operations.domain.repository;

import pl.wolfship.operations.domain.model.DeliveryCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DeliveryCodeRepository extends JpaRepository<DeliveryCode, UUID> {

    Optional<DeliveryCode> findByTaskIdAndRevokedAtIsNullAndUsedAtIsNull(UUID taskId);

    int countByTaskIdAndValidOn(UUID taskId, LocalDate validOn);
}
