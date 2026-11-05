package com.example.backend.shipping.domain.model.valueobject;

public record GeoPoint(double latitude, double longitude) {

    private static final double MAX_LATITUDE = 90;
    private static final double MAX_LONGITUDE = 180;

    public GeoPoint {
        if (Math.abs(latitude) > MAX_LATITUDE) {
            throw new IllegalArgumentException("Latitude out of range: " + latitude);
        }
        if (Math.abs(longitude) > MAX_LONGITUDE) {
            throw new IllegalArgumentException("Longitude out of range: " + longitude);
        }
    }
}
