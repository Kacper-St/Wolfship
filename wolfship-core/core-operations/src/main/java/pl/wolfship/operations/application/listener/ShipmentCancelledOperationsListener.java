package pl.wolfship.operations.application.listener;

import pl.wolfship.operations.application.OperationsService;
import pl.wolfship.events.ShipmentCancelledEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ShipmentCancelledOperationsListener {

    private final OperationsService operationsService;

    /**
     * Cancels the operations of a shipment after its cancellation has been committed by the shipping module.
     *
     * @param event the cancelled shipment
     */
    @ApplicationModuleListener
    public void onShipmentCancelled(ShipmentCancelledEvent event) {
        log.info("Cancelling operations for shipment: {}", event.trackingNumber());
        operationsService.cancelShipmentOperations(event.shipmentId());
    }
}
