package pl.wolfship.shipping.api;

import pl.wolfship.common.security.Requester;
import pl.wolfship.shipping.api.dto.CourierStopResponse;
import pl.wolfship.shipping.api.dto.ShipmentRequest;
import pl.wolfship.shipping.api.dto.ShipmentResponse;
import pl.wolfship.shipping.application.ShipmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.io.InputStream;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/shipments")
@RequiredArgsConstructor
public class ShipmentController {

    private final ShipmentService shipmentService;

    @PostMapping
    public ResponseEntity<ShipmentResponse> createShipment(@Valid @RequestBody ShipmentRequest request,
                                                           Requester requester) {

        UUID senderId = requester.id();
        ShipmentResponse response = shipmentService.createShipment(request, senderId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{trackingNumber}")
    public ResponseEntity<ShipmentResponse> trackShipment(@PathVariable String trackingNumber,
                                                          Requester requester) {

        ShipmentResponse response = shipmentService.getShipmentByTrackingNumber(trackingNumber, requester);
        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<Page<ShipmentResponse>> getMyShipments(
            Requester requester,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {

        return ResponseEntity.ok(shipmentService.getMyShipments(requester.id(), pageable));
    }

    @GetMapping("/routing-failures")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Page<ShipmentResponse>> getRoutingFailures(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {

        return ResponseEntity.ok(shipmentService.getRoutingFailures(pageable));
    }

    @GetMapping("/delayed")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Page<ShipmentResponse>> getDelayedShipments(
            @PageableDefault(size = 20, sort = "promisedDeliveryDate", direction = Sort.Direction.ASC)
            Pageable pageable) {

        return ResponseEntity.ok(shipmentService.getDelayedShipments(pageable));
    }

    @DeleteMapping("/{trackingNumber}")
    public ResponseEntity<Void> cancelShipment(@PathVariable String trackingNumber,
                                               Requester requester) {

        shipmentService.cancelShipment(trackingNumber, requester);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{trackingNumber}/stops")
    @PreAuthorize("hasRole('COURIER')")
    public ResponseEntity<List<CourierStopResponse>> getCourierStops(@PathVariable String trackingNumber,
                                                                     Requester requester) {

        return ResponseEntity.ok(shipmentService.getCourierStops(trackingNumber, requester));
    }

    @GetMapping("/{trackingNumber}/label")
    public ResponseEntity<InputStreamResource> getLabel(@PathVariable String trackingNumber,
                                                        Requester requester) {

        InputStream stream = shipmentService.getLabelStream(trackingNumber, requester);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + trackingNumber + ".pdf\"")
                .body(new InputStreamResource(stream));
    }
}