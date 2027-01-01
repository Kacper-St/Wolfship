package pl.wolfship.operations.domain.exception;

import pl.wolfship.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

public class DeliveryCodeLockedException extends BaseBusinessException {
    public DeliveryCodeLockedException(String trackingNumber) {
        super("Too many wrong delivery codes for shipment: " + trackingNumber, HttpStatus.LOCKED);
    }
}
