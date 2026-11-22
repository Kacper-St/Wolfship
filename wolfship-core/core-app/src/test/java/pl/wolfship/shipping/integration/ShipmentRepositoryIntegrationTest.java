package pl.wolfship.shipping.integration;

import pl.wolfship.shipping.domain.model.Shipment;
import pl.wolfship.shipping.domain.repository.ShipmentRepository;
import pl.wolfship.support.IntegrationTest;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import static pl.wolfship.support.GeocodingStubs.KRAKOW_POINT;
import static pl.wolfship.support.GeocodingStubs.WARSAW_POINT;
import static pl.wolfship.support.ShipmentBuilder.aShipment;
import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ShipmentRepository — integration")
class ShipmentRepositoryIntegrationTest extends IntegrationTest {

    @Autowired private ShipmentRepository shipmentRepository;
    @Autowired private EntityManager entityManager;

    @Test
    @Transactional
    @DisplayName("reads back sender and receiver addresses with coordinates")
    void readsBackAddresses() {
        Shipment shipment = aShipment().withId(null).build();
        shipment.locate(WARSAW_POINT, KRAKOW_POINT);
        shipmentRepository.saveAndFlush(shipment);
        entityManager.clear();

        Shipment found = shipmentRepository.findByTrackingNumber(shipment.getTrackingNumber()).orElseThrow();

        assertThat(found).isNotSameAs(shipment);
        assertThat(found.getSenderAddress()).isEqualTo(shipment.getSenderAddress());
        assertThat(found.getReceiverAddress()).isEqualTo(shipment.getReceiverAddress());
    }
}
