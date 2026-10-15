package com.example.backend.security;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.OAuthFlow;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("OpenApiConfig")
class OpenApiConfigTest {

    private static final String ISSUER_URI = "http://localhost:8180/realms/wolfship";

    private final OpenAPI openApi = new OpenApiConfig().openApi(ISSUER_URI);

    @Test
    @DisplayName("defines oauth2 authorization code flow with urls derived from issuer")
    void definesAuthorizationCodeFlowFromIssuer() {
        SecurityScheme scheme = openApi.getComponents().getSecuritySchemes().get(OpenApiConfig.SECURITY_SCHEME_NAME);
        OAuthFlow flow = scheme.getFlows().getAuthorizationCode();

        assertThat(scheme.getType()).isEqualTo(SecurityScheme.Type.OAUTH2);
        assertThat(flow.getAuthorizationUrl()).isEqualTo(ISSUER_URI + "/protocol/openid-connect/auth");
        assertThat(flow.getTokenUrl()).isEqualTo(ISSUER_URI + "/protocol/openid-connect/token");
    }

    @Test
    @DisplayName("requires keycloak scheme globally")
    void requiresKeycloakSchemeGlobally() {
        assertThat(openApi.getSecurity())
                .singleElement()
                .satisfies(requirement -> assertThat(requirement).containsKey(OpenApiConfig.SECURITY_SCHEME_NAME));
    }
}
