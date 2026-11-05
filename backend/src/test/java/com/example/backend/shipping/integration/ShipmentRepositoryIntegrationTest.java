package com.example.backend.shipping.integration;

import com.example.backend.shipping.domain.model.Shipment;
import com.example.backend.shipping.domain.repository.ShipmentRepository;
import com.example.backend.support.IntegrationTest;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import static com.example.backend.support.GeocodingStubs.KRAKOW_POINT;
import static com.example.backend.support.GeocodingStubs.WARSAW_POINT;
import static com.example.backend.support.ShipmentBuilder.aShipment;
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
