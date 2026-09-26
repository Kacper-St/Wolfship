package com.example.backend.support;

import com.example.backend.common.security.Requester;

import java.util.Set;
import java.util.UUID;

public final class Requesters {

    private Requesters() {
    }

    public static Requester owner(UUID id) {
        return new Requester(id, Set.of());
    }

    public static Requester admin() {
        return new Requester(UUID.randomUUID(), Set.of(Requester.ROLE_ADMIN));
    }

    public static Requester courier() {
        return new Requester(UUID.randomUUID(), Set.of(Requester.ROLE_COURIER));
    }

    public static Requester stranger() {
        return new Requester(UUID.randomUUID(), Set.of());
    }
}
