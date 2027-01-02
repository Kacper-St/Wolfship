package pl.wolfship.notification.mail;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import pl.wolfship.events.TaskCompletionStatus;
import pl.wolfship.notification.domain.model.NotificationType;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("MailTemplateRenderer")
class MailTemplateRendererTest {

    private static final String PUBLIC_BASE_URL = "https://wolfship.test";
    private static final String TRACKING_NUMBER = "WLF-20260929-ABCD1234";
    private static final String TRACKING_LINK = PUBLIC_BASE_URL + "/track/" + TRACKING_NUMBER;
    private static final String REACHED_STEP_MARK = "✓";
    private static final LocalDate PROMISED_DELIVERY_DATE = LocalDate.of(2026, 1, 5);
    private static final String FORMATTED_PROMISED_DELIVERY_DATE = "5 stycznia 2026";

    private final MailTemplateRenderer renderer = new MailTemplateRenderer(templateEngine(), PUBLIC_BASE_URL,
            Clock.fixed(Instant.parse("2026-12-16T10:00:00Z"), ZoneOffset.UTC));

    @ParameterizedTest(name = "{0}")
    @EnumSource(NotificationType.class)
    @DisplayName("every notification type renders its template and never links the shipment label")
    void rendersEveryTypeWithoutLabelLink(NotificationType type) {
        MailContent content = renderer.render(type, Map.of(
                MailModel.TRACKING_NUMBER, TRACKING_NUMBER,
                MailModel.STATUS, TaskCompletionStatus.PICKED_UP,
                MailModel.REACHED_STEP, 0,
                MailModel.PROMISED_DELIVERY_DATE, PROMISED_DELIVERY_DATE));

        assertThat(content.subject()).endsWith(TRACKING_NUMBER);
        assertThat(content.htmlBody())
                .contains(TRACKING_NUMBER, "cid:logo-light", "2026")
                .doesNotContain("/label", "/shipments/", "localhost");
        if (type != NotificationType.SHIPMENT_CANCELLED) {
            assertThat(content.htmlBody()).contains(TRACKING_LINK);
        }
        if (type == NotificationType.SHIPMENT_DELAYED) {
            assertThat(content.htmlBody()).contains(FORMATTED_PROMISED_DELIVERY_DATE);
        }
    }

    @ParameterizedTest(name = "{0} -> {1}, {2} reached steps")
    @CsvSource({
            "PICKED_UP, Paczka odebrana, 1",
            "IN_HUB, Paczka w drodze, 2",
            "OUT_FOR_DELIVERY, Paczka u kuriera, 3",
            "DELIVERED, Paczka doręczona, 4"
    })
    @DisplayName("status mail shows headline and progress of the reached stage")
    void showsReachedStage(TaskCompletionStatus status, String headline, int reachedSteps) {
        MailContent content = renderer.render(NotificationType.SHIPMENT_STATUS_CHANGED, Map.of(
                MailModel.TRACKING_NUMBER, TRACKING_NUMBER,
                MailModel.STATUS, status,
                MailModel.REACHED_STEP, reachedSteps - 1));

        assertThat(content.htmlBody()).contains(headline);
        assertThat(content.htmlBody().split(REACHED_STEP_MARK, -1)).hasSize(reachedSteps + 1);
    }

    @ParameterizedTest(name = "{2}")
    @CsvSource({
            "2027-01-04, false, Kolejna próba: 4 stycznia 2027.",
            ", false, Paczka wraca do nadawcy.",
            ", true, Paczka czeka w sortowni."
    })
    @DisplayName("failed delivery mail says what happens next")
    void showsWhatHappensAfterFailedDelivery(LocalDate nextAttemptDate, boolean requiresIntervention, String nextStep) {
        Map<String, Object> model = new HashMap<>();
        model.put(MailModel.TRACKING_NUMBER, TRACKING_NUMBER);
        model.put(MailModel.NEXT_ATTEMPT_DATE, nextAttemptDate);
        model.put(MailModel.REQUIRES_INTERVENTION, requiresIntervention);

        assertThat(renderer.render(NotificationType.DELIVERY_FAILED, model).htmlBody()).contains(nextStep);
    }

    @Test
    @DisplayName("delivery code mail shows the code with its day only in the body")
    void showsDeliveryCodeOnlyInBody() {
        String deliveryCode = "048213";

        MailContent content = renderer.render(NotificationType.DELIVERY_CODE, Map.of(
                MailModel.TRACKING_NUMBER, TRACKING_NUMBER,
                MailModel.DELIVERY_CODE, deliveryCode,
                MailModel.VALID_ON, LocalDate.of(2026, 12, 31)));

        assertThat(content.htmlBody()).contains(deliveryCode, "Kod jest ważny tylko 31 grudnia 2026.");
        assertThat(content.subject()).doesNotContain(deliveryCode);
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
