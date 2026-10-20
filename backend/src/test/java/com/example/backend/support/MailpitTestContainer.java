package com.example.backend.support;

import org.springframework.web.client.RestClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

import java.util.Map;

public class MailpitTestContainer extends GenericContainer<MailpitTestContainer> {

    private static final DockerImageName IMAGE = DockerImageName.parse("axllent/mailpit:v1.31.3");
    private static final String REALM_SMTP_HOST = "mailpit";
    private static final int SMTP_PORT = 1025;
    private static final int HTTP_PORT = 8025;

    MailpitTestContainer() {
        super(IMAGE);
        withNetwork(Network.SHARED);
        withNetworkAliases(REALM_SMTP_HOST);
        withExposedPorts(SMTP_PORT, HTTP_PORT);
        waitingFor(Wait.forHttp("/readyz").forPort(HTTP_PORT));
    }

    public int countMessagesTo(String email) {
        Map<?, ?> searchResult = RestClient.create("http://" + getHost() + ":" + getMappedPort(HTTP_PORT))
                .get()
                .uri("/api/v1/search?query={query}", "to:" + email)
                .retrieve()
                .body(Map.class);
        return (int) searchResult.get("messages_count");
    }
}
