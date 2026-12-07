package com.example.backend.notifications;

import com.example.backend.notifications.application.NotificationServiceImpl;
import com.example.backend.notifications.domain.model.NotificationStatus;
import com.example.backend.notifications.infrastructure.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("NotificationServiceImpl")
class NotificationServiceImplTest {

    private static final String PUBLIC_BASE_URL = "https://wolfship.test";
    private static final String RECIPIENT = "receiver@test.com";
    private static final String TRACKING_NUMBER = "WLF-20260929-ABCD1234";
    private static final String HISTORY_LINK = PUBLIC_BASE_URL + "/api/v1/tracking/" + TRACKING_NUMBER + "/history";

    @Mock
    private EmailService emailService;

    private NotificationServiceImpl notificationService;

    @BeforeEach
    void setUp() {
        notificationService = new NotificationServiceImpl(emailService, PUBLIC_BASE_URL);
    }

    private String sentBody() {
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendEmail(eq(RECIPIENT), anyString(), body.capture());
        return body.getValue();
    }

    @Test
    @DisplayName("shipment created mail links to label and history on public base url")
    void createdMailUsesPublicBaseUrl() {
        notificationService.notifyShipmentCreated(RECIPIENT, TRACKING_NUMBER, "labels/test-label.pdf");

        assertThat(sentBody())
                .contains(PUBLIC_BASE_URL + "/api/v1/shipments/" + TRACKING_NUMBER + "/label")
                .contains(HISTORY_LINK)
                .doesNotContain("localhost");
    }

    @Test
    @DisplayName("status changed mail links to history on public base url")
    void statusChangedMailUsesPublicBaseUrl() {
        notificationService.notifyStatusChanged(RECIPIENT, TRACKING_NUMBER,
                NotificationStatus.OUT_FOR_DELIVERY, "Kurier jedzie do odbiorcy");

        assertThat(sentBody())
                .contains(HISTORY_LINK)
                .contains(NotificationStatus.OUT_FOR_DELIVERY.name())
                .contains("Kurier jedzie do odbiorcy")
                .doesNotContain("localhost");
    }
}
