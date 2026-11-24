package pl.wolfship.operations.domain.exception;

import pl.wolfship.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

public class UnauthorizedScanException extends BaseBusinessException {
    public UnauthorizedScanException(String trackingNumber) {
        super("Courier is not authorized to scan shipment: " + trackingNumber, HttpStatus.FORBIDDEN);
    }
}