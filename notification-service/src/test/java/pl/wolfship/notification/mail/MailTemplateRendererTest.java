package pl.wolfship.notification.mail;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pl.wolfship.events.TaskCompletionStatus;
import pl.wolfship.notification.domain.model.NotificationType;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("MailTemplateRenderer")
class MailTemplateRendererTest {

    private static final String PUBLIC_BASE_URL = "https://wolfship.test";
    private static final String TRACKING_NUMBER = "WLF-20260929-ABCD1234";
    private static final String HISTORY_LINK = PUBLIC_BASE_URL + "/api/v1/tracking/" + TRACKING_NUMBER + "/history";

    private final MailTemplateRenderer renderer = new MailTemplateRenderer(PUBLIC_BASE_URL);

    @Test
    @DisplayName("shipment created mail links to label and history on public base url")
    void createdMailUsesPublicBaseUrl() {
        MailContent content = renderer.render(NotificationType.SHIPMENT_CREATED,
                Map.of(MailModel.TRACKING_NUMBER, TRACKING_NUMBER));

        assertThat(content.htmlBody())
                .contains(PUBLIC_BASE_URL + "/api/v1/shipments/" + TRACKING_NUMBER + "/label")
                .contains(HISTORY_LINK)
                .doesNotContain("localhost");
    }

    @Test
    @DisplayName("status changed mail links to history on public base url")
    void statusChangedMailUsesPublicBaseUrl() {
        MailContent content = renderer.render(NotificationType.SHIPMENT_STATUS_CHANGED, Map.of(
                MailModel.TRACKING_NUMBER, TRACKING_NUMBER,
                MailModel.STATUS, TaskCompletionStatus.OUT_FOR_DELIVERY,
                MailModel.DESCRIPTION, "Kurier jedzie do odbiorcy"));

        assertThat(content.htmlBody())
                .contains(HISTORY_LINK)
                .contains(TaskCompletionStatus.OUT_FOR_DELIVERY.name())
                .contains("Kurier jedzie do odbiorcy")
                .doesNotContain("localhost");
    }
}
