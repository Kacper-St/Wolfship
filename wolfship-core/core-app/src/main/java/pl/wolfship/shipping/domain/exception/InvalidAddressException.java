package pl.wolfship.shipping.domain.exception;

import pl.wolfship.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

public class InvalidAddressException extends BaseBusinessException {

    public InvalidAddressException(String message) {
        super(message, HttpStatus.BAD_REQUEST);
    }
}