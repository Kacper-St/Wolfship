package pl.wolfship.notification.mail;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import pl.wolfship.events.TaskCompletionStatus;
import pl.wolfship.notification.domain.model.NotificationType;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("MailTemplateRenderer")
class MailTemplateRendererTest {

    private static final String PUBLIC_BASE_URL = "https://wolfship.test";
    private static final String TRACKING_NUMBER = "WLF-20260929-ABCD1234";
    private static final String TRACKING_LINK = PUBLIC_BASE_URL + "/track/" + TRACKING_NUMBER;

    private final MailTemplateRenderer renderer = new MailTemplateRenderer(templateEngine(), PUBLIC_BASE_URL,
            Clock.fixed(Instant.parse("2026-12-16T10:00:00Z"), ZoneOffset.UTC));

    @Test
    @DisplayName("shipment created mail links only to public tracking page")
    void createdMailUsesPublicBaseUrl() {
        MailContent content = renderer.render(NotificationType.SHIPMENT_CREATED,
                Map.of(MailModel.TRACKING_NUMBER, TRACKING_NUMBER));

        assertThat(content.htmlBody())
                .contains(TRACKING_LINK)
                .doesNotContain("/label")
                .doesNotContain("localhost");
    }

    @Test
    @DisplayName("status changed mail links only to public tracking page")
    void statusChangedMailUsesPublicBaseUrl() {
        MailContent content = renderer.render(NotificationType.SHIPMENT_STATUS_CHANGED, Map.of(
                MailModel.TRACKING_NUMBER, TRACKING_NUMBER,
                MailModel.STATUS, TaskCompletionStatus.OUT_FOR_DELIVERY,
                MailModel.REACHED_STEP, 2));

        assertThat(content.htmlBody())
                .contains(TRACKING_LINK)
                .doesNotContain("/label")
                .doesNotContain("localhost");
    }

    private static SpringTemplateEngine templateEngine() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");

        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        return engine;
    }
}
