package com.example.backend.shipping.domain.model.valueobject;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import org.locationtech.jts.geom.Point;

@Embeddable
public record Address(

        @Column(nullable = false)
        String fullName,

        @Column(nullable = false)
        String email,

        @Column(nullable = false, length = 20)
        String phoneNumber,

        @Column(nullable = false)
        String street,

        @Column(nullable = false, length = 20)
        String houseNumber,

        @Column(length = 20)
        String apartmentNumber,

        @Column(nullable = false, length = 2)
        String country,

        @Column(nullable = false, length = 100)
        String city,

        @Column(nullable = false, length = 10)
        String zipCode,

        @Column(columnDefinition = "geometry(Point, 4326)")
        Point coordinates
) {
    public Address {
        requireText(fullName, "Full name");
        requireText(email, "Email");
        requireText(phoneNumber, "Phone number");
        requireText(street, "Street");
        requireText(houseNumber, "House number");
        requireText(country, "Country");
        requireText(city, "City");
        requireText(zipCode, "Zip code");
        country = country.toUpperCase();
    }

    public Address withCoordinates(Point coordinates) {
        return new Address(fullName, email, phoneNumber, street, houseNumber, apartmentNumber,
                country, city, zipCode, coordinates);
    }

    private static void requireText(String text, String fieldName) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException(fieldName + " is required");
        }
    }
}
