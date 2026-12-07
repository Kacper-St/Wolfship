package com.example.backend.support;

import com.example.backend.shipping.domain.model.Address;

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
        return Address.builder()
                .fullName("Jan Kowalski")
                .email(email)
                .phoneNumber("123456789")
                .street("Testowa")
                .houseNumber("1")
                .city(city)
                .zipCode("00-001")
                .build();
    }
}
