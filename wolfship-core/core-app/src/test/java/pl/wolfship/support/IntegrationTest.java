package pl.wolfship.support;

import pl.wolfship.shipping.application.GeocodingService;
import pl.wolfship.shipping.application.LabelService;
import pl.wolfship.tracking.application.TrackingService;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import({TestcontainersConfiguration.class, UserSeeder.class})
public abstract class IntegrationTest {

    private static final String LABEL_PATH = "labels/test-label.pdf";

    @MockitoBean
    protected GeocodingService geocodingService;

    @MockitoBean
    protected LabelService labelService;

    @MockitoBean
    protected JavaMailSender mailSender;

    @MockitoSpyBean
    protected TrackingService trackingService;

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private KeycloakTestRealm keycloakTestRealm;

    protected ApiClient api;

    @BeforeEach
    void setUpIntegrationTest() {
        api = new ApiClient(port, keycloakTestRealm);
        GeocodingStubs.stubCities(geocodingService);
        when(labelService.generateAndUploadLabel(any())).thenReturn(LABEL_PATH);
        when(mailSender.createMimeMessage()).thenAnswer(invocation -> new MimeMessage((Session) null));
    }
}
