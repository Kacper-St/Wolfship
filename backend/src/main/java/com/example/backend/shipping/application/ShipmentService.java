package com.example.backend.shipping.application;

import com.example.backend.common.security.Requester;
import com.example.backend.shipping.api.dto.ShipmentRequest;
import com.example.backend.shipping.api.dto.ShipmentResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.io.InputStream;
import java.util.List;
import java.util.UUID;

public interface ShipmentService {
    ShipmentResponse createShipment(ShipmentRequest request, UUID senderId);
    ShipmentResponse getShipmentByTrackingNumber(String trackingNumber, Requester requester);
    void cancelShipment(String trackingNumber, Requester requester);
    InputStream getLabelStream(String trackingNumber, Requester requester);
    Page<ShipmentResponse> getMyShipments(UUID senderId, Pageable pageable);
    Page<ShipmentResponse> getRoutingFailures(Pageable pageable);
}