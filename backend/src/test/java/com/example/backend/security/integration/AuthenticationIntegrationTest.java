package com.example.backend.security.integration;

import com.example.backend.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Authentication — integration")
class AuthenticationIntegrationTest extends IntegrationTest {

    private static final String NO_TOKEN = null;

    @Test
    @DisplayName("rejects request without token with 401")
    void rejectsRequestWithoutToken() {
        assertThat(api.myShipments(NO_TOKEN, "").getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("public tracking history does not require token")
    void trackingHistoryIsPublic() {
        assertThat(api.trackingHistory("WLF-20261001-ABCD1234").getStatusCode())
                .isNotEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("authenticated user without required role gets 403")
    void authenticatedUserWithoutRoleGetsForbidden() {
        String userToken = api.register("user-" + UUID.randomUUID() + "@test.com");

        assertThat(api.routingFailures(userToken).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }
}
