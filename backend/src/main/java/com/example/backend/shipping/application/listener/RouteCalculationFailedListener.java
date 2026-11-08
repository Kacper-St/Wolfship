package com.example.backend.shipping.application.listener;

import com.example.backend.routing.application.event.RouteCalculationFailedEvent;
import com.example.backend.shipping.domain.exception.ShipmentNotFoundException;
import com.example.backend.shipping.domain.model.Shipment;
import com.example.backend.shipping.domain.model.ShipmentStatus;
import com.example.backend.shipping.domain.model.valueobject.TrackingNumber;
import com.example.backend.shipping.domain.repository.ShipmentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Clock;

@Slf4j
@Component
@RequiredArgsConstructor
public class RouteCalculationFailedListener {

    private final ShipmentRepository shipmentRepository;
    private final Clock clock;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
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
