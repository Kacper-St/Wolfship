package com.example.backend.operations.application.listener;

import com.example.backend.operations.application.OperationsService;
import com.example.backend.shipping.application.event.ShipmentCancelledEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class ShipmentCancelledOperationsListener {

    private final OperationsService operationsService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onShipmentCancelled(ShipmentCancelledEvent event) {
        log.info("Cancelling operations for shipment: {}", event.trackingNumber());
        operationsService.cancelShipmentOperations(event.shipmentId());
    }
}
