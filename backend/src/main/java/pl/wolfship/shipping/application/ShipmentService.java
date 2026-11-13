package pl.wolfship.shipping.application;

import pl.wolfship.common.security.Requester;
import pl.wolfship.shipping.api.dto.ShipmentRequest;
import pl.wolfship.shipping.api.dto.ShipmentResponse;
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