package com.example.backend.shipping.domain.exception;

import com.example.backend.common.exception.BaseBusinessException;
import org.springframework.http.HttpStatus;

public class InvalidZipCodeException extends BaseBusinessException {

    public InvalidZipCodeException(String zipCode) {
        super("Invalid polish zip code: " + zipCode, HttpStatus.BAD_REQUEST);
    }
}
