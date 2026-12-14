package pl.wolfship.notifications;

import pl.wolfship.notifications.application.NotificationService;
import pl.wolfship.notifications.domain.model.NotificationStatus;
import pl.wolfship.notifications.domain.repository.ProcessedEventRepository;
import pl.wolfship.notifications.infrastructure.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("NotificationService")
class NotificationServiceTest {

    private static final String PUBLIC_BASE_URL = "https://wolfship.test";
    private static final String RECIPIENT = "receiver@test.com";
    private static final String TRACKING_NUMBER = "WLF-20260929-ABCD1234";
    private static final String HISTORY_LINK = PUBLIC_BASE_URL + "/api/v1/tracking/" + TRACKING_NUMBER + "/history";
    private static final UUID EVENT_ID = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-12-14T10:00:00Z");

    @Mock
    private EmailService emailService;

    @Mock
    private ProcessedEventRepository processedEventRepository;

    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        notificationService = new NotificationService(emailService, processedEventRepository,
                Clock.fixed(NOW, ZoneOffset.UTC), PUBLIC_BASE_URL);
        when(processedEventRepository.markProcessed(EVENT_ID, NOW)).thenReturn(1);
    }

    private String sentBody() {
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendEmail(eq(RECIPIENT), anyString(), body.capture());
        return body.getValue();
    }

    @Test
    @DisplayName("shipment created mail links to label and history on public base url")
    void createdMailUsesPublicBaseUrl() {
        notificationService.notifyShipmentCreated(EVENT_ID, RECIPIENT, TRACKING_NUMBER);

        assertThat(sentBody())
                .contains(PUBLIC_BASE_URL + "/api/v1/shipments/" + TRACKING_NUMBER + "/label")
                .contains(HISTORY_LINK)
                .doesNotContain("localhost");
    }

    @Test
    @DisplayName("status changed mail links to history on public base url")
    void statusChangedMailUsesPublicBaseUrl() {
        notificationService.notifyStatusChanged(EVENT_ID, RECIPIENT, TRACKING_NUMBER,
                NotificationStatus.OUT_FOR_DELIVERY, "Kurier jedzie do odbiorcy");

        assertThat(sentBody())
                .contains(HISTORY_LINK)
                .contains(NotificationStatus.OUT_FOR_DELIVERY.name())
                .contains("Kurier jedzie do odbiorcy")
                .doesNotContain("localhost");
    }
}
