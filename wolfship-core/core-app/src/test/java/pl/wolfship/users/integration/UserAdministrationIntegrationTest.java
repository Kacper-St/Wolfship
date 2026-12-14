package pl.wolfship.users.integration;

import pl.wolfship.support.IntegrationTest;
import pl.wolfship.support.KeycloakTestRealm;
import pl.wolfship.support.MailpitTestContainer;
import pl.wolfship.support.UserSeeder;
import pl.wolfship.users.api.dto.UserResponse;
import pl.wolfship.users.domain.model.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpClientErrorException;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

@DisplayName("User administration — integration")
class UserAdministrationIntegrationTest extends IntegrationTest {

    private static final String COURIER = "COURIER";
    private static final String USER = "USER";
    private static final Duration ASYNC_TIMEOUT = Duration.ofSeconds(10);

    @Autowired
    private UserSeeder userSeeder;

    @Autowired
    private KeycloakTestRealm keycloak;

    @Autowired
    private MailpitTestContainer mailpit;

    private String adminToken;

    @BeforeEach
    void logInAsAdmin() {
        userSeeder.seedAdmin();
        adminToken = api.login(UserSeeder.ADMIN_EMAIL, UserSeeder.PASSWORD);
    }

    @Test
    @DisplayName("admin creates courier who receives account setup mail")
    void adminCreatesCourier() {
        String email = uniqueEmail();

        ResponseEntity<UserResponse> created = api.createUser(adminToken, email, COURIER);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        UUID userId = created.getBody().id();
        assertThat(created.getHeaders().getLocation().getPath()).isEqualTo("/api/v1/users/" + userId);
        assertThat(keycloak.emailOf(userId)).isEqualTo(email);
        await().atMost(ASYNC_TIMEOUT).untilAsserted(() ->
                assertThat(mailpit.countMessagesTo(email)).isEqualTo(1));

        UserResponse courier = api.getUser(adminToken, userId).getBody();
        assertThat(courier.enabled()).isTrue();
        assertThat(courier.roles()).containsExactlyInAnyOrder(UserRole.USER, UserRole.COURIER);
    }

    @Test
    @DisplayName("rejects email that is already taken with 409")
    void rejectsTakenEmail() {
        String email = uniqueEmail();
        keycloak.createUser(email, USER);

        assertThat(api.createUser(adminToken, email, COURIER).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("rejects invalid email with 400")
    void rejectsInvalidEmail() {
        assertThat(api.createUser(adminToken, "not-an-email", COURIER).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("returns 404 for unknown user")
    void returnsNotFoundForUnknownUser() {
        assertThat(api.getUser(adminToken, UUID.randomUUID()).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("forbids user administration to regular user")
    void forbidsRegularUser() {
        String userToken = api.register(uniqueEmail());

        assertThat(api.createUser(userToken, uniqueEmail(), COURIER).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("update changes name and replaces roles")
    void updateReplacesRoles() {
        UUID userId = keycloak.createUser(uniqueEmail(), COURIER);

        ResponseEntity<UserResponse> updated = api.updateUser(adminToken, userId, "Anna", "Nowak", "ADMIN");

        assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
        UserResponse user = api.getUser(adminToken, userId).getBody();
        assertThat(user.firstName()).isEqualTo("Anna");
        assertThat(user.lastName()).isEqualTo("Nowak");
        assertThat(user.roles()).containsExactlyInAnyOrder(UserRole.USER, UserRole.ADMIN);
    }

    @Test
    @DisplayName("disabled user is kept but can no longer log in")
    void disabledUserCannotLogIn() {
        String email = uniqueEmail();
        UUID userId = keycloak.createUser(email, USER);
        assertThat(api.login(email, UserSeeder.PASSWORD)).isNotBlank();

        assertThat(api.disableUser(adminToken, userId).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        assertThat(api.getUser(adminToken, userId).getBody().enabled()).isFalse();
        assertThatThrownBy(() -> api.login(email, UserSeeder.PASSWORD))
                .isInstanceOf(HttpClientErrorException.class);
    }

    @Test
    @DisplayName("total number of users matches the last non-empty page")
    void pagesThroughUsers() {
        int totalUsers = (int) usersPage(0).get("totalElements");

        assertThat((List<?>) usersPage(totalUsers - 1).get("content")).hasSize(1);
        assertThat((List<?>) usersPage(totalUsers).get("content")).isEmpty();
    }

    private Map<?, ?> usersPage(int page) {
        ResponseEntity<Map<?, ?>> response = api.getUsers(adminToken, page, 1);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return response.getBody();
    }

    private String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@test.com";
    }
}
