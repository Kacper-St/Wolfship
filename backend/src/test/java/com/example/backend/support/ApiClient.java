package com.example.backend.support;

import com.example.backend.shipping.api.dto.ShipmentResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;

import java.util.Map;

public class ApiClient {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String DEFAULT_SIZE = "M";
    private static final String USER_ROLE = "USER";

    private final RestClient restClient;
    private final KeycloakTestRealm keycloak;

    ApiClient(int port, KeycloakTestRealm keycloak) {
        this.keycloak = keycloak;
        this.restClient = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .defaultStatusHandler(HttpStatusCode::isError, (request, response) -> {
                })
                .build();
    }

    public String register(String email) {
        keycloak.createUser(email, USER_ROLE);
        return keycloak.token(email, KeycloakTestRealm.PASSWORD);
    }

    public String login(String email, String password) {
        return keycloak.token(email, password);
    }

    public ResponseEntity<ShipmentResponse> createShipment(String token, String senderCity, String receiverCity) {
        return restClient.post()
                .uri("/api/v1/shipments")
                .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "senderAddress", address(senderCity, "sender@test.com"),
                        "receiverAddress", address(receiverCity, "receiver@test.com"),
                        "size", DEFAULT_SIZE))
                .retrieve()
                .toEntity(ShipmentResponse.class);
    }

    public ResponseEntity<Void> scan(String token, String trackingNumber) {
        return restClient.post()
                .uri("/api/v1/operations/scan")
                .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("trackingNumber", trackingNumber))
                .retrieve()
                .toBodilessEntity();
    }

    public ResponseEntity<ShipmentResponse> getShipment(String token, String trackingNumber) {
        return restClient.get()
                .uri("/api/v1/shipments/{trackingNumber}", trackingNumber)
                .headers(headers -> authorize(headers, token))
                .retrieve()
                .toEntity(ShipmentResponse.class);
    }

    public ResponseEntity<Void> getLabel(String token, String trackingNumber) {
        return restClient.get()
                .uri("/api/v1/shipments/{trackingNumber}/label", trackingNumber)
                .headers(headers -> authorize(headers, token))
                .retrieve()
                .toBodilessEntity();
    }

    public ResponseEntity<Void> cancel(String token, String trackingNumber) {
        return restClient.delete()
                .uri("/api/v1/shipments/{trackingNumber}", trackingNumber)
                .headers(headers -> authorize(headers, token))
                .retrieve()
                .toBodilessEntity();
    }

    public ResponseEntity<String> myShipments(String token, String query) {
        return restClient.get()
                .uri("/api/v1/shipments" + query)
                .headers(headers -> authorize(headers, token))
                .retrieve()
                .toEntity(String.class);
    }

    public ResponseEntity<String> routingFailures(String token) {
        return restClient.get()
                .uri("/api/v1/shipments/routing-failures")
                .headers(headers -> authorize(headers, token))
                .retrieve()
                .toEntity(String.class);
    }

    public ResponseEntity<String> trackingHistory(String trackingNumber) {
        return restClient.get()
                .uri("/api/v1/tracking/{trackingNumber}/history", trackingNumber)
                .retrieve()
                .toEntity(String.class);
    }

    private void authorize(HttpHeaders headers, String token) {
        if (token != null) {
            headers.set(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token);
        }
    }

    private Map<String, Object> address(String city, String email) {
        return Map.of(
                "fullName", "Jan Kowalski",
                "email", email,
                "phoneNumber", "123456789",
                "street", "Testowa",
                "houseNumber", "1",
                "country", "PL",
                "city", city,
                "zipCode", "00-001");
    }
}
