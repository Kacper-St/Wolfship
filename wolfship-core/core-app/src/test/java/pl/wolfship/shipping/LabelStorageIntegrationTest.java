package pl.wolfship.shipping;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import pl.wolfship.shipping.infrastructure.S3Config;
import pl.wolfship.shipping.application.LabelService;
import pl.wolfship.shipping.application.PdfLabelService;
import pl.wolfship.shipping.domain.exception.LabelUnavailableException;
import pl.wolfship.shipping.domain.model.Shipment;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;

import java.io.InputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static pl.wolfship.support.ShipmentBuilder.aShipment;

@SpringJUnitConfig({S3Config.class, PdfLabelService.class})
@DisplayName("Label storage · integration")
class LabelStorageIntegrationTest {

    private static final String ACCESS_KEY = "wolfship";
    private static final String SECRET_KEY = "wolfship-secret";
    private static final String BUCKET = "wolfship-labels";
    private static final int S3_PORT = 8333;

    private static final GenericContainer<?> SEAWEEDFS = new GenericContainer<>("chrislusf/seaweedfs:4.53")
            .withCommand("server", "-dir=/data", "-s3")
            .withEnv("AWS_ACCESS_KEY_ID", ACCESS_KEY)
            .withEnv("AWS_SECRET_ACCESS_KEY", SECRET_KEY)
            .withExposedPorts(S3_PORT)
            .waitingFor(Wait.forListeningPort());

    static {
        SEAWEEDFS.start();
    }

    @DynamicPropertySource
    static void s3Properties(DynamicPropertyRegistry registry) {
        registry.add("app.s3.endpoint", () -> "http://" + SEAWEEDFS.getHost() + ":" + SEAWEEDFS.getMappedPort(S3_PORT));
        registry.add("app.s3.region", () -> "eu-central-1");
        registry.add("app.s3.access-key", () -> ACCESS_KEY);
        registry.add("app.s3.secret-key", () -> SECRET_KEY);
        registry.add("app.s3.bucket", () -> BUCKET);
    }

    @Autowired
    private S3Client s3Client;

    @Autowired
    private LabelService labelService;

    @BeforeEach
    void createBucket() {
        try {
            s3Client.headBucket(request -> request.bucket(BUCKET));
        } catch (NoSuchBucketException e) {
            s3Client.createBucket(request -> request.bucket(BUCKET));
        }
    }

    @Test
    @DisplayName("stores, reads and deletes a pdf label")
    void storesReadsAndDeletesLabel() throws Exception {
        Shipment shipment = aShipment().build();

        String path = labelService.generateAndUploadLabel(shipment);

        try (InputStream label = labelService.getLabelStream(path)) {
            assertThat(new String(label.readNBytes(4))).isEqualTo("%PDF");
        }

        labelService.deleteLabel(path);

        assertThatThrownBy(() -> labelService.getLabelStream(path))
                .isInstanceOf(LabelUnavailableException.class);
    }
}
