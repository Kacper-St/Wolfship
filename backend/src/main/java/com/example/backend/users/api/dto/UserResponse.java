package com.example.backend.users.api.dto;

import com.example.backend.users.domain.model.UserRole;

import java.util.Set;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String email,
        String firstName,
        String lastName,
        boolean enabled,
        Set<UserRole> roles
) {
}
