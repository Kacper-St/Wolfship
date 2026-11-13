package pl.wolfship.shipping.domain.exception;

import pl.wolfship.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

public class ShipmentAccessDeniedException extends BaseBusinessException {

    public ShipmentAccessDeniedException(String trackingNumber) {
        super("Access denied to shipment: " + trackingNumber, HttpStatus.FORBIDDEN);
    }
}
