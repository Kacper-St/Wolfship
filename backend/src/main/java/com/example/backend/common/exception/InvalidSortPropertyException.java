package com.example.backend.common.exception;

import org.springframework.http.HttpStatus;

public class InvalidSortPropertyException extends BaseBusinessException {

    public InvalidSortPropertyException(String property) {
        super("Sorting by '" + property + "' is not allowed", HttpStatus.BAD_REQUEST);
    }
}
