package pl.wolfship.operations.domain.exception;

import pl.wolfship.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

import java.util.UUID;

public class CourierNotEligibleForTaskException extends BaseBusinessException {
    public CourierNotEligibleForTaskException(UUID courierId, UUID taskId) {
        super("Courier " + courierId + " cannot perform task: " + taskId, HttpStatus.UNPROCESSABLE_CONTENT);
    }
}
