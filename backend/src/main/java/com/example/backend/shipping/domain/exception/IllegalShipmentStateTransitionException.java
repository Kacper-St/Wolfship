package com.example.backend.shipping.domain.exception;

import com.example.backend.common.exception.BaseBusinessException;
import com.example.backend.shipping.domain.model.ShipmentStatus;
import org.springframework.http.HttpStatus;

public class IllegalShipmentStateTransitionException extends BaseBusinessException {

    public IllegalShipmentStateTransitionException(String trackingNumber, ShipmentStatus from, ShipmentStatus to) {
        super("Shipment " + trackingNumber + " cannot change status from " + from + " to " + to,
                HttpStatus.CONFLICT);
    }
}
