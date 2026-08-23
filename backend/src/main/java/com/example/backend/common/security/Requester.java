package com.example.backend.common.security;

import java.util.Set;
import java.util.UUID;

public record Requester(UUID id, Set<String> roles) {

    public static final String ROLE_ADMIN = "ROLE_ADMIN";
    public static final String ROLE_COURIER = "ROLE_COURIER";

    public Requester {
        roles = Set.copyOf(roles);
    }

    public boolean isAdmin() {
        return roles.contains(ROLE_ADMIN);
    }

    public boolean isCourier() {
        return roles.contains(ROLE_COURIER);
    }
}
