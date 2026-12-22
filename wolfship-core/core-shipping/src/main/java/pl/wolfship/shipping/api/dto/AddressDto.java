package pl.wolfship.shipping.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AddressDto(

        @NotBlank(message = "Full name is required")
        String fullName,

        @NotBlank(message = "Email is required")
        @Email
        String email,

        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = "\\+?[0-9]{7,15}", message = "Invalid phone number")
        String phoneNumber,

        @NotBlank(message = "Street is required")
        String street,

        @NotBlank(message = "House number is required")
        String houseNumber,

        String apartmentNumber,

        @NotBlank
        @Size(min = 2, max = 2)
        String country,

        @NotBlank(message = "City is required")
        String city,

        @NotBlank(message = "Zip code is required")
        @Size(max = 10)
        String zipCode
) {
    private static final String DEFAULT_COUNTRY = "PL";

    public AddressDto {
        if (country == null) {
            country = DEFAULT_COUNTRY;
        }
    }
}
