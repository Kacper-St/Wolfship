package com.example.backend.security.integration;

import com.example.backend.support.IntegrationTest;
import com.example.backend.support.KeycloakTestRealm;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Authentication — integration")
class AuthenticationIntegrationTest extends IntegrationTest {

    private static final String NO_TOKEN = null;
    private static final String USER_ROLE = "USER";
    private static final int TAMPERED_CHARACTER_OFFSET = 10;

    @Autowired
    private KeycloakTestRealm keycloak;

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

    @Test
    @DisplayName("accepts access token issued by keycloak for the api")
    void acceptsKeycloakToken() {
        String userToken = api.register("user-" + UUID.randomUUID() + "@test.com");

        assertThat(api.myShipments(userToken, "").getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("rejects token without wolfship-api audience with 401")
    void rejectsTokenWithoutApiAudience() {
        String email = "user-" + UUID.randomUUID() + "@test.com";
        keycloak.createUser(email, USER_ROLE);
        String tokenWithoutAudience = keycloak.tokenWithoutApiAudience(email, KeycloakTestRealm.PASSWORD);

        assertThat(api.myShipments(tokenWithoutAudience, "").getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("rejects token with tampered signature with 401")
    void rejectsTamperedToken() {
        String userToken = api.register("user-" + UUID.randomUUID() + "@test.com");

        assertThat(api.myShipments(tamperSignature(userToken), "").getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    private String tamperSignature(String token) {
        int position = token.length() - TAMPERED_CHARACTER_OFFSET;
        char replacement = token.charAt(position) == 'A' ? 'B' : 'A';
        return token.substring(0, position) + replacement + token.substring(position + 1);
    }
}
