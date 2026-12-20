package pl.wolfship.shipping.application.sla;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import pl.wolfship.common.time.BusinessCalendar;
import pl.wolfship.events.ShipmentDelayedEvent;
import pl.wolfship.shipping.domain.model.Shipment;
import pl.wolfship.shipping.domain.model.ShipmentStatus;
import pl.wolfship.shipping.domain.repository.ShipmentRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ShipmentDelayService {

    private static final int BATCH_SIZE = 100;

    private final ShipmentRepository shipmentRepository;
    private final BusinessCalendar calendar;
    private final TransactionTemplate transactionTemplate;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    /**
     * Marks active shipments whose promised delivery date has passed as delayed and publishes
     * {@link ShipmentDelayedEvent} for each of them. Shipments are processed in batches, each in its own
     * transaction, and locked with {@code SKIP LOCKED}, so several instances can run the check at the same time
     * without taking the same shipments. A shipment is marked only once, so running the check again is harmless.
     */
    public void markOverdueShipments() {
        LocalDate today = calendar.today();
        int markedCount = 0;
        int batchCount;
        do {
            batchCount = transactionTemplate.execute(status -> markBatch(today));
            markedCount += batchCount;
        } while (batchCount > 0);

        log.info("Marked {} overdue shipments as delayed", markedCount);
    }

    private int markBatch(LocalDate today) {
        List<Shipment> overdue = shipmentRepository.findOverdueForUpdate(
                today, ShipmentStatus.slaTrackedStatuses(), Limit.of(BATCH_SIZE));
        for (Shipment shipment : overdue) {
            if (shipment.markDelayed(clock)) {
                publishDelayed(shipment);
            }
        }
        return overdue.size();
    }

    private void publishDelayed(Shipment shipment) {
        eventPublisher.publishEvent(new ShipmentDelayedEvent(
                UUID.randomUUID(),
                Instant.now(clock),
                shipment.getId(),
                shipment.getTrackingNumber().value(),
                shipment.getPromisedDeliveryDate(),
                shipment.getReceiverAddress().email(),
                shipment.getSenderAddress().email()
        ));
    }
}
