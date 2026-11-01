package com.example.backend.shipping.application;

import com.example.backend.shipping.application.event.ShipmentCreatedEvent;
import com.example.backend.shipping.domain.model.Shipment;
import com.example.backend.shipping.domain.repository.ShipmentRepository;
import lombok.RequiredArgsConstructor;
import org.locationtech.jts.geom.Point;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ShipmentPersistenceService {

    private final ShipmentRepository shipmentRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public Shipment saveAndPublishCreated(Shipment shipment) {
        Shipment saved = shipmentRepository.save(shipment);
        publishShipmentCreatedEvent(saved);
        return saved;
    }

    private void publishShipmentCreatedEvent(Shipment shipment) {
        Point senderPoint = shipment.getSenderAddress().getCoordinates();
        Point receiverPoint = shipment.getReceiverAddress().getCoordinates();

        eventPublisher.publishEvent(new ShipmentCreatedEvent(
                shipment.getId(),
                shipment.getTrackingNumber().value(),
                shipment.getSenderId(),
                shipment.getReceiverAddress().getEmail(),
                receiverPoint.getY(),
                receiverPoint.getX(),
                senderPoint.getY(),
                senderPoint.getX(),
                shipment.getLabelUrl()
        ));
    }
}