package com.example.backend.shipping.domain.model.valueobject;

import com.example.backend.shipping.domain.exception.InvalidTrackingNumberException;

import java.util.regex.Pattern;

public record TrackingNumber(String value) {

    public static final String PREFIX = "WLF-";

    private static final Pattern FORMAT = Pattern.compile(PREFIX + "\\d{8}-[0-9A-F]{8}");

    public TrackingNumber {
        if (value == null || !FORMAT.matcher(value).matches()) {
            throw new InvalidTrackingNumberException(value);
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
