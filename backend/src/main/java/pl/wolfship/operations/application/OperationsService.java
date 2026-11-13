package pl.wolfship.operations.application;

import pl.wolfship.operations.api.dto.TaskResponse;
import pl.wolfship.operations.api.dto.ScanRequest;

import java.util.List;
import java.util.UUID;

public interface OperationsService {
    void scanShipment(ScanRequest request, UUID courierId);
    List<TaskResponse> getMyCourierTasks(UUID courierId);
    List<TaskResponse> getUnassignedTasks();
    void cancelShipmentOperations(UUID shipmentId);
}