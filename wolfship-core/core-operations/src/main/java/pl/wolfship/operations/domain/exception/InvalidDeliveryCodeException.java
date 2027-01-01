package pl.wolfship.operations.domain.exception;

import pl.wolfship.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

public class InvalidDeliveryCodeException extends BaseBusinessException {
    public InvalidDeliveryCodeException(String message) {
        super(message, HttpStatus.UNPROCESSABLE_CONTENT);
    }
}
