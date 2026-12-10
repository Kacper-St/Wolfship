package pl.wolfship.shipping.application.listener;

import pl.wolfship.events.RouteCalculationFailedEvent;
import pl.wolfship.shipping.domain.exception.ShipmentNotFoundException;
import pl.wolfship.shipping.domain.model.Shipment;
import pl.wolfship.shipping.domain.model.ShipmentStatus;
import pl.wolfship.shipping.domain.model.valueobject.TrackingNumber;
import pl.wolfship.shipping.domain.repository.ShipmentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import java.time.Clock;

@Slf4j
@Component
@RequiredArgsConstructor
public class RouteCalculationFailedListener {

    private final ShipmentRepository shipmentRepository;
    private final Clock clock;

    /**
     * Moves the shipment to {@code ROUTING_FAILED} in a new transaction. The event is ignored if the shipment
     * has already left {@code CREATED}, for example because it was cancelled in the meantime.
     *
     * @param event failure reported by the routing module
     * @throws ShipmentNotFoundException if the shipment does not exist
     */
    @ApplicationModuleListener
    public void onRouteCalculationFailed(RouteCalculationFailedEvent event) {
        log.info("Marking shipment {} as {}", event.trackingNumber(), ShipmentStatus.ROUTING_FAILED);

        Shipment shipment = shipmentRepository
                .findByTrackingNumber(new TrackingNumber(event.trackingNumber()))
                .orElseThrow(() -> new ShipmentNotFoundException("Shipment not found: " + event.trackingNumber()));

        if (!shipment.getStatus().canTransitionTo(ShipmentStatus.ROUTING_FAILED)) {
            log.warn("Ignoring routing failure for shipment {} in status {}",
                    event.trackingNumber(), shipment.getStatus());
            return;
        }

        shipment.changeStatus(ShipmentStatus.ROUTING_FAILED, clock);
        shipmentRepository.save(shipment);
    }
}
