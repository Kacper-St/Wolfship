package pl.wolfship.shipping.application;

import pl.wolfship.shipping.application.event.ShipmentCreatedEvent;
import pl.wolfship.shipping.domain.model.Shipment;
import pl.wolfship.shipping.domain.model.valueobject.GeoPoint;
import pl.wolfship.shipping.domain.repository.ShipmentRepository;
import lombok.RequiredArgsConstructor;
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
        GeoPoint senderCoordinates = shipment.getSenderAddress().coordinates();
        GeoPoint receiverCoordinates = shipment.getReceiverAddress().coordinates();

        eventPublisher.publishEvent(new ShipmentCreatedEvent(
                shipment.getId(),
                shipment.getTrackingNumber().value(),
                shipment.getSenderId(),
                shipment.getReceiverAddress().email(),
                receiverCoordinates.latitude(),
                receiverCoordinates.longitude(),
                senderCoordinates.latitude(),
                senderCoordinates.longitude(),
                shipment.getLabelUrl()
        ));
    }
}