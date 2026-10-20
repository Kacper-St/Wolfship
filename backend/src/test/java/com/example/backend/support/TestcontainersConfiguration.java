package com.example.backend.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {

    private static final DockerImageName POSTGIS_IMAGE = DockerImageName.parse("postgis/postgis:17-3.5-alpine")
            .asCompatibleSubstituteFor("postgres");

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer(POSTGIS_IMAGE);
    }

    @Bean
    MailpitTestContainer mailpitContainer() {
        return new MailpitTestContainer();
    }

    @Bean
    KeycloakTestContainer keycloakContainer() {
        return new KeycloakTestContainer();
    }

    @Bean
    DynamicPropertyRegistrar keycloakProperties(KeycloakTestContainer keycloak) {
        return registry -> {
            registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", keycloak::issuerUri);
            registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri", keycloak::jwkSetUri);
            registry.add("app.keycloak.server-url", keycloak::serverUrl);
            registry.add("app.keycloak.admin-client-secret", () -> KeycloakTestContainer.ADMIN_CLIENT_SECRET);
        };
    }

    @Bean
    KeycloakTestRealm keycloakTestRealm(KeycloakTestContainer keycloak) {
        return new KeycloakTestRealm(keycloak.serverUrl());
    }
}
