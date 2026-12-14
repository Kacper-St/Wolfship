package pl.wolfship.operations.domain.exception;

import pl.wolfship.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

public class CourierAlreadyExistsException extends BaseBusinessException {
    public CourierAlreadyExistsException(String message) {
        super(message, HttpStatus.CONFLICT);
    }
}
