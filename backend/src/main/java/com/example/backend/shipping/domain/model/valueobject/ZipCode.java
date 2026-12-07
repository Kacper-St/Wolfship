package com.example.backend.shipping.domain.model.valueobject;

import java.util.regex.Pattern;

public record ZipCode(String value) {

    private static final int MAX_LENGTH = 10;
    private static final Pattern POLISH_FORMAT = Pattern.compile("\\d{2}-\\d{3}");

    public ZipCode {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Zip code is required");
        }
        value = value.strip();
        if (value.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("Zip code is too long: " + value);
        }
    }

    public boolean isPolish() {
        return POLISH_FORMAT.matcher(value).matches();
    }

    @Override
    public String toString() {
        return value;
    }
}
