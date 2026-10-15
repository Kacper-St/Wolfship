package com.example.backend.support;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class KeycloakTestRealm {

    public static final String PASSWORD = "seeded-password";

    private static final String REALM = "wolfship";
    private static final String E2E_CLIENT_ID = "wolfship-e2e";
    private static final String E2E_NO_AUDIENCE_CLIENT_ID = "wolfship-e2e-no-audience";
    private static final String API_AUDIENCE = "wolfship-api";
    private static final String ADMIN_TOKEN_PATH = "/realms/master/protocol/openid-connect/token";
    private static final String TOKEN_PATH = "/realms/" + REALM + "/protocol/openid-connect/token";
    private static final String ADMIN_REALM_PATH = "/admin/realms/" + REALM;
    private static final String ADMIN_CLI_CLIENT_ID = "admin-cli";
    private static final String BEARER_PREFIX = "Bearer ";
    private static final String ACCESS_TOKEN_KEY = "access_token";

    private final RestClient restClient;

    KeycloakTestRealm(String serverUrl) {
        this.restClient = RestClient.builder().baseUrl(serverUrl).build();
        registerE2eClient(E2E_CLIENT_ID, List.of(apiAudienceMapper()));
        registerE2eClient(E2E_NO_AUDIENCE_CLIENT_ID, List.of());
    }

    public UUID createUser(String email, String role) {
        String adminToken = adminToken();
        ResponseEntity<Void> response = restClient.post()
                .uri(ADMIN_REALM_PATH + "/users")
                .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "username", email,
                        "email", email,
                        "firstName", "Jan",
                        "lastName", "Testowy",
                        "enabled", true,
                        "emailVerified", true,
                        "credentials", List.of(Map.of("type", "password", "value", PASSWORD, "temporary", false))))
                .retrieve()
                .toBodilessEntity();

        UUID userId = idFromLocation(response.getHeaders().getLocation());
        assignRealmRole(adminToken, userId, role);
        return userId;
    }

    public String token(String email, String password) {
        return userToken(E2E_CLIENT_ID, email, password);
    }

    public String tokenWithoutApiAudience(String email, String password) {
        return userToken(E2E_NO_AUDIENCE_CLIENT_ID, email, password);
    }

    public String emailOf(UUID userId) {
        Map<?, ?> user = restClient.get()
                .uri(ADMIN_REALM_PATH + "/users/{id}", userId)
                .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + adminToken())
                .retrieve()
                .body(Map.class);
        return (String) user.get("email");
    }

    private String userToken(String clientId, String email, String password) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "password");
        form.add("client_id", clientId);
        form.add("username", email);
        form.add("password", password);
        return requestToken(TOKEN_PATH, form);
    }

    private void registerE2eClient(String clientId, List<Map<String, Object>> protocolMappers) {
        restClient.post()
                .uri(ADMIN_REALM_PATH + "/clients")
                .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + adminToken())
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "clientId", clientId,
                        "publicClient", true,
                        "standardFlowEnabled", false,
                        "directAccessGrantsEnabled", true,
                        "protocolMappers", protocolMappers))
                .retrieve()
                .toBodilessEntity();
    }

    private Map<String, Object> apiAudienceMapper() {
        return Map.of(
                "name", "wolfship-api-audience",
                "protocol", "openid-connect",
                "protocolMapper", "oidc-audience-mapper",
                "config", Map.of(
                        "included.custom.audience", API_AUDIENCE,
                        "access.token.claim", "true"));
    }

    private void assignRealmRole(String adminToken, UUID userId, String role) {
        Map<?, ?> roleRepresentation = restClient.get()
                .uri(ADMIN_REALM_PATH + "/roles/{role}", role)
                .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + adminToken)
                .retrieve()
                .body(Map.class);

        restClient.post()
                .uri(ADMIN_REALM_PATH + "/users/{id}/role-mappings/realm", userId)
                .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(List.of(roleRepresentation))
                .retrieve()
                .toBodilessEntity();
    }

    private String adminToken() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "password");
        form.add("client_id", ADMIN_CLI_CLIENT_ID);
        form.add("username", KeycloakTestContainer.ADMIN_USERNAME);
        form.add("password", KeycloakTestContainer.ADMIN_PASSWORD);
        return requestToken(ADMIN_TOKEN_PATH, form);
    }

    private String requestToken(String path, MultiValueMap<String, String> form) {
        Map<?, ?> response = restClient.post()
                .uri(path)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(Map.class);
        return (String) response.get(ACCESS_TOKEN_KEY);
    }

    private UUID idFromLocation(URI location) {
        String path = location.getPath();
        return UUID.fromString(path.substring(path.lastIndexOf('/') + 1));
    }
}
