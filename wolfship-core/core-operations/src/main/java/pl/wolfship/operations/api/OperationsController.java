package pl.wolfship.operations.api;

import pl.wolfship.operations.api.dto.AssignCourierRequest;
import pl.wolfship.operations.api.dto.CourierResponse;
import pl.wolfship.operations.api.dto.ScanRequest;
import pl.wolfship.operations.api.dto.TaskResponse;
import pl.wolfship.operations.application.CourierService;
import pl.wolfship.operations.application.OperationsService;
import pl.wolfship.common.security.Requester;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/operations")
@RequiredArgsConstructor
public class OperationsController {

    private final OperationsService operationsService;
    private final CourierService courierService;

    @PostMapping("/scan")
    @PreAuthorize("hasRole('COURIER')")
    public ResponseEntity<Void> scan(@Valid @RequestBody ScanRequest request,
                                     Requester requester) {
        operationsService.scanShipment(request, requester.id());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/my-tasks")
    @PreAuthorize("hasRole('COURIER')")
    public ResponseEntity<List<TaskResponse>> getMyTasks(Requester requester) {
        return ResponseEntity.ok(operationsService.getMyCourierTasks(requester.id()));
    }

    @GetMapping("/unassigned-tasks")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<TaskResponse>> getUnassignedTasks() {
        return ResponseEntity.ok(operationsService.getUnassignedTasks());
    }

    @PostMapping("/couriers")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CourierResponse> assignCourier(@Valid @RequestBody AssignCourierRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(courierService.assignCourier(request));
    }

    @GetMapping("/couriers/{courierId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CourierResponse> getCourier(@PathVariable UUID courierId) {
        return ResponseEntity.ok(courierService.getCourierById(courierId));
    }
}