package com.example.backend.operations.api.dto;

import jakarta.validation.constraints.NotBlank;

public record ScanRequest(
        @NotBlank String trackingNumber
) {}