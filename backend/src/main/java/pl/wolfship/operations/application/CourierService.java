package pl.wolfship.operations.application;

import pl.wolfship.operations.api.dto.AssignCourierRequest;
import pl.wolfship.operations.api.dto.CourierResponse;
import pl.wolfship.operations.domain.model.Courier;
import pl.wolfship.routing.application.event.RouteCalculatedEvent;

import java.util.UUID;

public interface CourierService {
    void createTasksForRoute(RouteCalculatedEvent event);
    Courier getCourierByUserId(UUID userId);
    CourierResponse getCourierById(UUID courierId);
    CourierResponse assignCourier(AssignCourierRequest request);
}