package pl.wolfship.operations.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ScanRequest(
        @NotBlank String trackingNumber,
        @Pattern(regexp = "\\d{6}") String deliveryCode
) {}