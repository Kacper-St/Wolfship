package com.example.backend.shipping.domain.exception;

import com.example.backend.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

public class ShipmentAccessDeniedException extends BaseBusinessException {

    public ShipmentAccessDeniedException(String trackingNumber) {
        super("Access denied to shipment: " + trackingNumber, HttpStatus.FORBIDDEN);
    }
}
