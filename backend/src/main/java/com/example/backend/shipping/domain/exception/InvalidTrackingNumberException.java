package com.example.backend.shipping.domain.exception;

import com.example.backend.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

public class InvalidTrackingNumberException extends BaseBusinessException {

    public InvalidTrackingNumberException(String trackingNumber) {
        super("Invalid tracking number: " + trackingNumber, HttpStatus.BAD_REQUEST);
    }
}
