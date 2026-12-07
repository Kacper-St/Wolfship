package com.example.backend.shipping;

import com.example.backend.shipping.domain.exception.InvalidZipCodeException;
import com.example.backend.shipping.domain.model.valueobject.Address;
import com.example.backend.shipping.domain.model.valueobject.ZipCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static com.example.backend.support.AddressBuilder.anAddress;
import static com.example.backend.support.GeocodingStubs.WARSAW_POINT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Address")
class AddressTest {

    @Test
    @DisplayName("accepts address without apartment number and coordinates")
    void acceptsAddressWithoutOptionalFields() {
        Address address = anAddress().build();

        assertThat(address.apartmentNumber()).isNull();
        assertThat(address.coordinates()).isNull();
    }

    @Test
    @DisplayName("converts country to upper case")
    void convertsCountryToUpperCase() {
        Address address = new Address("Jan Kowalski", "jan@test.com", "123456789", "Testowa", "1", null,
                "pl", "Warszawa", new ZipCode("00-001"), null);

        assertThat(address.country()).isEqualTo("PL");
    }

    @ParameterizedTest
    @CsvSource(nullValues = "null", value = {
            "null, jan@test.com, 123456789, Testowa, 1, PL, Warszawa, 00-001, Full name is required",
            "Jan Kowalski, null, 123456789, Testowa, 1, PL, Warszawa, 00-001, Email is required",
            "Jan Kowalski, jan@test.com, null, Testowa, 1, PL, Warszawa, 00-001, Phone number is required",
            "Jan Kowalski, jan@test.com, 123456789, ' ', 1, PL, Warszawa, 00-001, Street is required",
            "Jan Kowalski, jan@test.com, 123456789, Testowa, '', PL, Warszawa, 00-001, House number is required",
            "Jan Kowalski, jan@test.com, 123456789, Testowa, 1, null, Warszawa, 00-001, Country is required",
            "Jan Kowalski, jan@test.com, 123456789, Testowa, 1, PL, ' ', 00-001, City is required",
            "Jan Kowalski, jan@test.com, 123456789, Testowa, 1, PL, Warszawa, null, Zip code is required"
    })
    @DisplayName("rejects address without required field")
    void rejectsMissingRequiredField(String fullName, String email, String phoneNumber, String street,
                                     String houseNumber, String country, String city, ZipCode zipCode,
                                     String expectedMessage) {
        assertThatThrownBy(() -> new Address(fullName, email, phoneNumber, street, houseNumber, null,
                country, city, zipCode, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(expectedMessage);
    }

    @ParameterizedTest
    @CsvSource({"PL, 00-026", "DE, 10117"})
    @DisplayName("accepts zip code valid for its country")
    void acceptsZipCodeValidForCountry(String country, ZipCode zipCode) {
        Address address = new Address("Jan Kowalski", "jan@test.com", "123456789", "Testowa", "1", null,
                country, "Miasto", zipCode, null);

        assertThat(address.zipCode()).isEqualTo(zipCode);
    }

    @Test
    @DisplayName("rejects polish address with zip code in foreign format")
    void rejectsPolishAddressWithForeignZipCode() {
        assertThatThrownBy(() -> new Address("Jan Kowalski", "jan@test.com", "123456789", "Testowa", "1", null,
                "PL", "Warszawa", new ZipCode("00026"), null))
                .isInstanceOf(InvalidZipCodeException.class);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "null", value = {"2A, Testowa 1/2A", "null, Testowa 1"})
    @DisplayName("street line includes apartment number when present")
    void buildsStreetLine(String apartmentNumber, String expectedLine) {
        Address address = new Address("Jan Kowalski", "jan@test.com", "123456789", "Testowa", "1", apartmentNumber,
                "PL", "Warszawa", new ZipCode("00-001"), null);

        assertThat(address.streetLine()).isEqualTo(expectedLine);
    }

    @Test
    @DisplayName("returns copy with coordinates and keeps original unchanged")
    void returnsCopyWithCoordinates() {
        Address address = anAddress().build();

        Address located = address.withCoordinates(WARSAW_POINT);

        assertThat(located.coordinates()).isEqualTo(WARSAW_POINT);
        assertThat(located).usingRecursiveComparison().ignoringFields("coordinates").isEqualTo(address);
        assertThat(address.coordinates()).isNull();
    }
}
