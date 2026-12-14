package pl.wolfship.shipping.domain.model.valueobject;

import pl.wolfship.shipping.domain.exception.InvalidZipCodeException;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.util.Locale;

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
        ZipCode zipCode,

        @Column(columnDefinition = "geometry(Point, 4326)")
        GeoPoint coordinates
) {
    private static final String POLAND = "PL";

    public Address {
        requireText(fullName, "Full name");
        requireText(email, "Email");
        requireText(phoneNumber, "Phone number");
        requireText(street, "Street");
        requireText(houseNumber, "House number");
        requireText(country, "Country");
        requireText(city, "City");
        if (zipCode == null) {
            throw new IllegalArgumentException("Zip code is required");
        }
        country = country.toUpperCase(Locale.ROOT);
        if (POLAND.equals(country) && !zipCode.isPolish()) {
            throw new InvalidZipCodeException(zipCode.value());
        }
    }

    public Address withCoordinates(GeoPoint coordinates) {
        return new Address(fullName, email, phoneNumber, street, houseNumber, apartmentNumber,
                country, city, zipCode, coordinates);
    }

    public String streetLine() {
        String streetAndHouse = street + " " + houseNumber;
        if (apartmentNumber == null || apartmentNumber.isBlank()) {
            return streetAndHouse;
        }
        return streetAndHouse + "/" + apartmentNumber;
    }

    public String cityLine() {
        return zipCode + " " + city;
    }

    private static void requireText(String text, String fieldName) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException(fieldName + " is required");
        }
    }
}
