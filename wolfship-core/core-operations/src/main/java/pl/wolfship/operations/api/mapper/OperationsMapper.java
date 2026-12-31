package pl.wolfship.operations.api.mapper;

import pl.wolfship.operations.api.dto.CourierResponse;
import pl.wolfship.operations.api.dto.DeliveryAttemptResponse;
import pl.wolfship.operations.api.dto.EscalationResponse;
import pl.wolfship.operations.api.dto.TaskResponse;
import pl.wolfship.operations.domain.model.Courier;
import pl.wolfship.operations.domain.model.DeliveryAttempt;
import pl.wolfship.operations.domain.model.Task;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.time.LocalDate;

@Mapper(componentModel = "spring")
public interface OperationsMapper {

    CourierResponse toCourierResponse(Courier courier);

    @Mapping(target = "courier", source = "courier")
    TaskResponse toTaskResponse(Task task);

    DeliveryAttemptResponse toDeliveryAttemptResponse(DeliveryAttempt attempt, LocalDate nextAttemptDate, boolean returnToSender);

    @Mapping(target = "trackingNumber", source = "task.trackingNumber")
    EscalationResponse toEscalationResponse(DeliveryAttempt attempt);
}