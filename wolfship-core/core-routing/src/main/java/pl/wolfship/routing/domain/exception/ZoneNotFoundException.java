package pl.wolfship.routing.domain.exception;

import pl.wolfship.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

public class ZoneNotFoundException extends BaseBusinessException {
    public ZoneNotFoundException(String message) {
        super(message, HttpStatus.NOT_FOUND);
    }
}