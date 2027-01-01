package pl.wolfship.operations.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ManualDeliveryRequest(@NotBlank @Size(max = 500) String reason) {}
