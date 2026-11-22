package pl.wolfship.users.api.dto;

import java.util.UUID;

public record UserSummaryResponse(
        UUID id,
        String email,
        String firstName,
        String lastName,
        boolean enabled
) {
}
