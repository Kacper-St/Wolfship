package pl.wolfship.shipping.domain.exception;

import pl.wolfship.common.exception.BaseBusinessException;
import pl.wolfship.shipping.domain.model.ShipmentStatus;
import org.springframework.http.HttpStatus;

public class IllegalShipmentStateTransitionException extends BaseBusinessException {

    public IllegalShipmentStateTransitionException(String trackingNumber, ShipmentStatus from, ShipmentStatus to) {
        super("Shipment " + trackingNumber + " cannot change status from " + from + " to " + to,
                HttpStatus.CONFLICT);
    }
}
