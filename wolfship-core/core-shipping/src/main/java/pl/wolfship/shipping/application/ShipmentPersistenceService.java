package pl.wolfship.shipping.application;

import pl.wolfship.events.ShipmentCreatedEvent;
import pl.wolfship.shipping.domain.model.Shipment;
import pl.wolfship.shipping.domain.model.valueobject.Address;
import pl.wolfship.shipping.domain.model.valueobject.GeoPoint;
import pl.wolfship.shipping.domain.repository.ShipmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ShipmentPersistenceService {

    private final ShipmentRepository shipmentRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    /**
     * Stores a new shipment and publishes {@link ShipmentCreatedEvent} in the same transaction.
     * Kept separate from {@link ShipmentService} so that the transaction covers only the database write,
     * while geocoding and label upload run before it. Listeners receive the event only after a successful commit.
     *
     * @param shipment fully prepared shipment with geocoded addresses and a label
     * @return the stored shipment with its generated identifier
     */
    @Transactional
    public Shipment saveAndPublishCreated(Shipment shipment) {
        Shipment saved = shipmentRepository.save(shipment);
        publishShipmentCreatedEvent(saved);
        return saved;
    }

    private void publishShipmentCreatedEvent(Shipment shipment) {
        Address senderAddress = shipment.getSenderAddress();
        Address receiverAddress = shipment.getReceiverAddress();
        GeoPoint senderCoordinates = senderAddress.coordinates();
        GeoPoint receiverCoordinates = receiverAddress.coordinates();

        eventPublisher.publishEvent(new ShipmentCreatedEvent(
                UUID.randomUUID(),
                Instant.now(clock),
                shipment.getId(),
                shipment.getTrackingNumber().value(),
                shipment.getSenderId(),
                receiverAddress.email(),
                receiverCoordinates.latitude(),
                receiverCoordinates.longitude(),
                senderCoordinates.latitude(),
                senderCoordinates.longitude(),
                receiverAddress.fullName(),
                senderAddress.city(),
                receiverAddress.city()
        ));
    }
}