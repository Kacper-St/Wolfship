package pl.wolfship.operations.domain.exception;

import pl.wolfship.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

public class CourierNotFoundException extends BaseBusinessException {
    public CourierNotFoundException(String message) {
        super(message, HttpStatus.NOT_FOUND);
    }
}