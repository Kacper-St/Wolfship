package com.example.backend.shipping.domain.repository;

import com.example.backend.shipping.domain.model.Shipment;
import com.example.backend.shipping.domain.model.ShipmentStatus;
import com.example.backend.shipping.domain.model.valueobject.TrackingNumber;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ShipmentRepository extends JpaRepository<Shipment, UUID> {

    Optional<Shipment> findByTrackingNumber(TrackingNumber trackingNumber);

    Page<Shipment> findAllBySenderId(UUID senderId, Pageable pageable);

    Page<Shipment> findAllByStatus(ShipmentStatus status, Pageable pageable);
}
