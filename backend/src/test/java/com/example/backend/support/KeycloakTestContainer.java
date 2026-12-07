package com.example.backend.support;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

import java.time.Duration;

class KeycloakTestContainer extends GenericContainer<KeycloakTestContainer> {

    static final String ADMIN_USERNAME = "admin";
    static final String ADMIN_PASSWORD = "test-admin-password";
    static final String ADMIN_CLIENT_SECRET = "test-admin-client-secret";

    private static final DockerImageName IMAGE = DockerImageName.parse("quay.io/keycloak/keycloak:26.7.5");
    private static final String REALM_FILE = "../infra/keycloak/wolfship-realm.json";
    private static final String IMPORT_PATH = "/opt/keycloak/data/import/wolfship-realm.json";
    private static final String REALM_PATH = "/realms/wolfship";
    private static final String JWK_SET_PATH = "/protocol/openid-connect/certs";
    private static final int HTTP_PORT = 8080;
    private static final int MANAGEMENT_PORT = 9000;
    private static final Duration STARTUP_TIMEOUT = Duration.ofMinutes(3);

    KeycloakTestContainer() {
        super(IMAGE);
        withNetwork(Network.SHARED);
        withCommand("start-dev", "--import-realm");
        withEnv("KC_BOOTSTRAP_ADMIN_USERNAME", ADMIN_USERNAME);
        withEnv("KC_BOOTSTRAP_ADMIN_PASSWORD", ADMIN_PASSWORD);
        withEnv("KC_HEALTH_ENABLED", "true");
        withEnv("KEYCLOAK_ADMIN_CLIENT_SECRET", ADMIN_CLIENT_SECRET);
        withEnv("WOLFSHIP_ADMIN_INITIAL_PASSWORD", "test-initial-password");
        withCopyFileToContainer(MountableFile.forHostPath(REALM_FILE), IMPORT_PATH);
        withExposedPorts(HTTP_PORT, MANAGEMENT_PORT);
        waitingFor(Wait.forHttp("/health/ready").forPort(MANAGEMENT_PORT).withStartupTimeout(STARTUP_TIMEOUT));
    }

    String serverUrl() {
        return "http://" + getHost() + ":" + getMappedPort(HTTP_PORT);
    }

    String issuerUri() {
        return serverUrl() + REALM_PATH;
    }

    String jwkSetUri() {
        return issuerUri() + JWK_SET_PATH;
    }
}
