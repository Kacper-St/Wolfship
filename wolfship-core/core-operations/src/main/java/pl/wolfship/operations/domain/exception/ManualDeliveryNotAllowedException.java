package pl.wolfship.operations.domain.exception;

import pl.wolfship.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

import java.util.UUID;

public class ManualDeliveryNotAllowedException extends BaseBusinessException {
    public ManualDeliveryNotAllowedException(UUID taskId) {
        super("Only a pending delivery that is out with a courier can be confirmed manually: " + taskId,
                HttpStatus.CONFLICT);
    }
}
