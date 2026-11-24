package pl.wolfship.shipping.domain.exception;

import pl.wolfship.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

public class ShipmentNotFoundException extends BaseBusinessException {

    public ShipmentNotFoundException(String message) {
        super(message, HttpStatus.NOT_FOUND);
    }
}