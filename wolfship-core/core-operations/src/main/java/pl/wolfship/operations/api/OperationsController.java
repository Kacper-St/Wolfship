package pl.wolfship.operations.api;

import pl.wolfship.operations.api.dto.AssignCourierRequest;
import pl.wolfship.operations.api.dto.AssignTaskCourierRequest;
import pl.wolfship.operations.api.dto.CourierResponse;
import pl.wolfship.operations.api.dto.DeliveryAttemptResponse;
import pl.wolfship.operations.api.dto.EscalationResponse;
import pl.wolfship.operations.api.dto.FailedAttemptRequest;
import pl.wolfship.operations.api.dto.ManualDeliveryRequest;
import pl.wolfship.operations.api.dto.ScanRequest;
import pl.wolfship.operations.api.dto.TaskResponse;
import pl.wolfship.operations.application.CourierService;
import pl.wolfship.operations.application.DeliveryAttemptService;
import pl.wolfship.operations.application.DeliveryCodeService;
import pl.wolfship.operations.application.OperationsService;
import pl.wolfship.common.security.Requester;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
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
    private final DeliveryAttemptService deliveryAttemptService;
    private final DeliveryCodeService deliveryCodeService;

    @PostMapping("/scan")
    @PreAuthorize("hasRole('COURIER')")
    public ResponseEntity<Void> scan(@Valid @RequestBody ScanRequest request,
                                     Requester requester) {
        operationsService.scanShipment(request, requester.id());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/tasks/{taskId}/failed-attempts")
    @PreAuthorize("hasRole('COURIER')")
    public ResponseEntity<DeliveryAttemptResponse> reportFailedAttempt(@PathVariable UUID taskId,
                                                                       @Valid @RequestBody FailedAttemptRequest request,
                                                                       Requester requester) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(deliveryAttemptService.reportFailure(taskId, request, requester.id()));
    }

    @PostMapping("/tasks/{taskId}/delivery-code")
    @PreAuthorize("hasRole('COURIER')")
    public ResponseEntity<Void> reissueDeliveryCode(@PathVariable UUID taskId, Requester requester) {
        deliveryCodeService.reissue(taskId, requester.id());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/tasks/{taskId}/manual-delivery")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> confirmDelivery(@PathVariable UUID taskId,
                                                @Valid @RequestBody ManualDeliveryRequest request,
                                                Requester requester) {
        operationsService.confirmDelivery(taskId, request, requester.id());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/tasks/{taskId}/courier")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<TaskResponse> assignCourierToTask(@PathVariable UUID taskId,
                                                            @Valid @RequestBody AssignTaskCourierRequest request) {
        return ResponseEntity.ok(courierService.assignCourierToTask(taskId, request.courierId()));
    }

    @GetMapping("/my-tasks")
    @PreAuthorize("hasRole('COURIER')")
    public ResponseEntity<List<TaskResponse>> getMyTasks(Requester requester) {
        return ResponseEntity.ok(operationsService.getMyCourierTasks(requester.id()));
    }

    @GetMapping("/escalations")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Page<EscalationResponse>> getEscalations(
            @PageableDefault(size = 20, sort = "attemptedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(deliveryAttemptService.getEscalations(pageable));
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