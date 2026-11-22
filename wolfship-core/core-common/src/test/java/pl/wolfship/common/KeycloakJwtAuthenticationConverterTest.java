package pl.wolfship.common;

import pl.wolfship.common.security.KeycloakJwtAuthenticationConverter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("KeycloakJwtAuthenticationConverter")
class KeycloakJwtAuthenticationConverterTest {

    private static final String SUBJECT = UUID.randomUUID().toString();

    private final KeycloakJwtAuthenticationConverter converter = new KeycloakJwtAuthenticationConverter();

    @Test
    @DisplayName("maps realm roles to ROLE_ prefixed authorities")
    void mapsRealmRolesToAuthorities() {
        Jwt jwt = jwtBuilder()
                .claim("realm_access", Map.of("roles", List.of("ADMIN", "USER")))
                .build();

        AbstractAuthenticationToken authentication = converter.convert(jwt);

        assertThat(authentication.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("ROLE_ADMIN", "ROLE_USER");
    }

    @Test
    @DisplayName("grants no authorities when realm_access claim is missing")
    void grantsNoAuthoritiesWithoutRealmAccess() {
        Jwt jwt = jwtBuilder().build();

        AbstractAuthenticationToken authentication = converter.convert(jwt);

        assertThat(authentication.getAuthorities()).isEmpty();
    }

    @Test
    @DisplayName("grants no authorities when realm_access has no roles")
    void grantsNoAuthoritiesWithoutRoles() {
        Jwt jwt = jwtBuilder()
                .claim("realm_access", Map.of())
                .build();

        AbstractAuthenticationToken authentication = converter.convert(jwt);

        assertThat(authentication.getAuthorities()).isEmpty();
    }

    @Test
    @DisplayName("uses sub claim as principal name")
    void usesSubjectAsPrincipalName() {
        Jwt jwt = jwtBuilder().build();

        AbstractAuthenticationToken authentication = converter.convert(jwt);

        assertThat(authentication.getName()).isEqualTo(SUBJECT);
    }

    private Jwt.Builder jwtBuilder() {
        return Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject(SUBJECT);
    }
}
