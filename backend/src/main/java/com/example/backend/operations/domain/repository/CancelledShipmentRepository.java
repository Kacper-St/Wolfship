package com.example.backend.operations.domain.repository;

import com.example.backend.operations.domain.model.CancelledShipment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface CancelledShipmentRepository extends JpaRepository<CancelledShipment, UUID> {
}
