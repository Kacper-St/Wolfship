package pl.wolfship.shipping.application.listener;

import pl.wolfship.events.CourierAssignmentsChangedEvent;
import pl.wolfship.shipping.domain.model.ShipmentCourierStop;
import pl.wolfship.shipping.domain.repository.ShipmentCourierStopRepository;
import pl.wolfship.shipping.domain.repository.ShipmentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class CourierAssignmentsChangedListener {

    private final ShipmentRepository shipmentRepository;
    private final ShipmentCourierStopRepository courierStopRepository;

    /**
     * Replaces the courier stops of a shipment in a new transaction, so a replaced courier loses access to
     * the address. A repeated event, or one older than the stored stops, is ignored. The shipment row is locked,
     * because two events handled at the same time could otherwise both leave their stops behind.
     *
     * @param event all current stops of the shipment
     */
    @ApplicationModuleListener
    public void onCourierAssignmentsChanged(CourierAssignmentsChangedEvent event) {
        if (shipmentRepository.findWithLockById(event.shipmentId()).isEmpty()) {
            log.warn("Ignoring courier stops of unknown shipment {}", event.shipmentId());
            return;
        }

        List<ShipmentCourierStop> currentStops = courierStopRepository.findAllByShipmentId(event.shipmentId());
        if (currentStops.stream().anyMatch(stop -> !stop.getAssignedAt().isBefore(event.occurredAt()))) {
            log.debug("Ignoring repeated or outdated courier stops of shipment {}", event.shipmentId());
            return;
        }

        courierStopRepository.deleteAllInBatch(currentStops);
        courierStopRepository.saveAll(event.stops().stream()
                .map(stop -> new ShipmentCourierStop(
                        event.shipmentId(), stop.courierUserId(), stop.address(), event.occurredAt()))
                .toList());
        log.info("Stored {} courier stops of shipment {}", event.stops().size(), event.shipmentId());
    }
}
