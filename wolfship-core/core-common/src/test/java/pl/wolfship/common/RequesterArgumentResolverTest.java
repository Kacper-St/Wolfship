package pl.wolfship.common;

import pl.wolfship.common.security.Requester;
import pl.wolfship.common.security.RequesterArgumentResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("RequesterArgumentResolver")
class RequesterArgumentResolverTest {

    private static final UUID USER_ID = UUID.randomUUID();

    private final RequesterArgumentResolver resolver = new RequesterArgumentResolver();

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("builds requester with id from sub claim")
    void buildsRequesterIdFromSubject() {
        authenticate("ROLE_USER");

        Requester requester = resolver.resolveArgument(null, null, null, null);

        assertThat(requester.id()).isEqualTo(USER_ID);
    }

    @Test
    @DisplayName("builds requester with roles from authorities")
    void buildsRequesterRolesFromAuthorities() {
        authenticate("ROLE_ADMIN", "ROLE_USER");

        Requester requester = resolver.resolveArgument(null, null, null, null);

        assertThat(requester.roles()).containsExactlyInAnyOrder("ROLE_ADMIN", "ROLE_USER");
        assertThat(requester.isAdmin()).isTrue();
        assertThat(requester.isCourier()).isFalse();
    }

    @Test
    @DisplayName("recognises courier role")
    void recognisesCourier() {
        authenticate("ROLE_COURIER");

        Requester requester = resolver.resolveArgument(null, null, null, null);

        assertThat(requester.isCourier()).isTrue();
        assertThat(requester.isAdmin()).isFalse();
    }

    private void authenticate(String... roles) {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject(USER_ID.toString())
                .build();
        List<SimpleGrantedAuthority> authorities = new ArrayList<>();
        for (String role : roles) {
            authorities.add(new SimpleGrantedAuthority(role));
        }
        SecurityContextHolder.getContext()
                .setAuthentication(new JwtAuthenticationToken(jwt, authorities, USER_ID.toString()));
    }
}
