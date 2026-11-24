package pl.wolfship.shipping.domain.exception;

import pl.wolfship.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

public class InvalidTrackingNumberException extends BaseBusinessException {

    public InvalidTrackingNumberException(String trackingNumber) {
        super("Invalid tracking number: " + trackingNumber, HttpStatus.BAD_REQUEST);
    }
}
