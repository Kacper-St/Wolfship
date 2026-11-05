package com.example.backend.support;

import com.example.backend.shipping.domain.model.valueobject.Address;
import com.example.backend.shipping.domain.model.valueobject.ZipCode;

public final class AddressBuilder {

    private String city = GeocodingStubs.WARSAW;
    private String email = "receiver@test.com";

    private AddressBuilder() {
    }

    public static AddressBuilder anAddress() {
        return new AddressBuilder();
    }

    public AddressBuilder withCity(String city) {
        this.city = city;
        return this;
    }

    public AddressBuilder withEmail(String email) {
        this.email = email;
        return this;
    }

    public Address build() {
        return new Address("Jan Kowalski", email, "123456789", "Testowa", "1", null,
                "PL", city, new ZipCode("00-001"), null);
    }
}
