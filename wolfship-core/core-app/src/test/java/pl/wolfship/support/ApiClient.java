package pl.wolfship.support;

import pl.wolfship.events.DeliveryFailureReason;
import pl.wolfship.shipping.api.dto.QuoteResponse;
import pl.wolfship.shipping.api.dto.ShipmentResponse;
import pl.wolfship.users.api.dto.UserResponse;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class ApiClient {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String DEFAULT_SIZE = "M";
    private static final int DEFAULT_WEIGHT_GRAMS = 1_000;
    private static final String DEFAULT_SERVICE_LEVEL = "STANDARD";
    private static final String DEFAULT_ZIP_CODE = "00-001";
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
        return createShipment(token, senderCity, receiverCity, DEFAULT_ZIP_CODE);
    }

    public ResponseEntity<ShipmentResponse> createShipment(String token, String senderCity, String receiverCity,
                                                           String receiverZipCode) {
        return restClient.post()
                .uri("/api/v1/shipments")
                .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "senderAddress", address(senderCity, DEFAULT_ZIP_CODE, "sender@test.com"),
                        "receiverAddress", address(receiverCity, receiverZipCode, "receiver@test.com"),
                        "size", DEFAULT_SIZE,
                        "weightGrams", DEFAULT_WEIGHT_GRAMS,
                        "serviceLevel", DEFAULT_SERVICE_LEVEL))
                .retrieve()
                .toEntity(ShipmentResponse.class);
    }

    public ResponseEntity<QuoteResponse> quote() {
        return restClient.post()
                .uri("/api/v1/quotes")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "size", DEFAULT_SIZE,
                        "weightGrams", DEFAULT_WEIGHT_GRAMS,
                        "serviceLevel", DEFAULT_SERVICE_LEVEL))
                .retrieve()
                .toEntity(QuoteResponse.class);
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

    public ResponseEntity<Void> scanDelivery(String token, String trackingNumber, String deliveryCode) {
        return restClient.post()
                .uri("/api/v1/operations/scan")
                .headers(headers -> authorize(headers, token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("trackingNumber", trackingNumber, "deliveryCode", deliveryCode))
                .retrieve()
                .toBodilessEntity();
    }

    public ResponseEntity<Void> reportFailedAttempt(String token, UUID taskId, DeliveryFailureReason reason) {
        return restClient.post()
                .uri("/api/v1/operations/tasks/{taskId}/failed-attempts", taskId)
                .headers(headers -> authorize(headers, token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("reason", reason))
                .retrieve()
                .toBodilessEntity();
    }

    public ResponseEntity<Void> reissueDeliveryCode(String token, UUID taskId) {
        return restClient.post()
                .uri("/api/v1/operations/tasks/{taskId}/delivery-code", taskId)
                .headers(headers -> authorize(headers, token))
                .retrieve()
                .toBodilessEntity();
    }

    public ResponseEntity<Void> confirmDelivery(String token, UUID taskId, String reason) {
        return restClient.post()
                .uri("/api/v1/operations/tasks/{taskId}/manual-delivery", taskId)
                .headers(headers -> authorize(headers, token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("reason", reason))
                .retrieve()
                .toBodilessEntity();
    }

    public ResponseEntity<Void> assignCourier(String token, UUID taskId, UUID courierId) {
        return restClient.put()
                .uri("/api/v1/operations/tasks/{taskId}/courier", taskId)
                .headers(headers -> authorize(headers, token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("courierId", courierId))
                .retrieve()
                .toBodilessEntity();
    }

    public ResponseEntity<String> myTasks(String token) {
        return restClient.get()
                .uri("/api/v1/operations/my-tasks")
                .headers(headers -> authorize(headers, token))
                .retrieve()
                .toEntity(String.class);
    }

    public ResponseEntity<String> courierStops(String token, String trackingNumber) {
        return restClient.get()
                .uri("/api/v1/shipments/{trackingNumber}/stops", trackingNumber)
                .headers(headers -> authorize(headers, token))
                .retrieve()
                .toEntity(String.class);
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

    public ResponseEntity<String> delayedShipments(String token) {
        return restClient.get()
                .uri("/api/v1/shipments/delayed")
                .headers(headers -> authorize(headers, token))
                .retrieve()
                .toEntity(String.class);
    }

    public ResponseEntity<UserResponse> createUser(String token, String email, String role) {
        return restClient.post()
                .uri("/api/v1/users")
                .headers(headers -> authorize(headers, token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", email, "firstName", "Jan", "lastName", "Kowalski", "roles", List.of(role)))
                .exchange(this::toUserResponse);
    }

    public ResponseEntity<UserResponse> getUser(String token, UUID userId) {
        return restClient.get()
                .uri("/api/v1/users/{id}", userId)
                .headers(headers -> authorize(headers, token))
                .exchange(this::toUserResponse);
    }

    public ResponseEntity<Map<?, ?>> getUsers(String token, int page, int size) {
        return restClient.get()
                .uri("/api/v1/users?page={page}&size={size}", page, size)
                .headers(headers -> authorize(headers, token))
                .retrieve()
                .toEntity(new ParameterizedTypeReference<>() {
                });
    }

    public ResponseEntity<UserResponse> updateUser(String token, UUID userId, String firstName, String lastName,
                                                   String role) {
        return restClient.put()
                .uri("/api/v1/users/{id}", userId)
                .headers(headers -> authorize(headers, token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("firstName", firstName, "lastName", lastName, "roles", List.of(role)))
                .exchange(this::toUserResponse);
    }

    public ResponseEntity<Void> disableUser(String token, UUID userId) {
        return restClient.delete()
                .uri("/api/v1/users/{id}", userId)
                .headers(headers -> authorize(headers, token))
                .retrieve()
                .toBodilessEntity();
    }

    public ResponseEntity<String> trackingHistory(String trackingNumber) {
        return restClient.get()
                .uri("/api/v1/tracking/{trackingNumber}/history", trackingNumber)
                .retrieve()
                .toEntity(String.class);
    }

    private ResponseEntity<UserResponse> toUserResponse(HttpRequest request, ConvertibleClientHttpResponse response)
            throws IOException {
        ResponseEntity.BodyBuilder entity = ResponseEntity.status(response.getStatusCode())
                .headers(response.getHeaders());
        if (response.getStatusCode().isError()) {
            return entity.build();
        }
        return entity.body(response.bodyTo(UserResponse.class));
    }

    private void authorize(HttpHeaders headers, String token) {
        if (token != null) {
            headers.set(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token);
        }
    }

    private Map<String, Object> address(String city, String zipCode, String email) {
        return Map.of(
                "fullName", "Jan Kowalski",
                "email", email,
                "phoneNumber", "123456789",
                "street", "Testowa",
                "houseNumber", "1",
                "country", "PL",
                "city", city,
                "zipCode", zipCode);
    }
}
