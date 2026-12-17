package pl.wolfship.notification.mail;

import pl.wolfship.notification.domain.model.NotificationType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.thymeleaf.ITemplateEngine;
import org.thymeleaf.context.Context;

import java.time.Clock;
import java.time.Year;
import java.util.Locale;
import java.util.Map;

@Component
public class MailTemplateRenderer {

    private static final String TEMPLATE_DIRECTORY = "mail/";
    private static final String PUBLIC_BASE_URL = "publicBaseUrl";
    private static final String YEAR = "year";
    private static final Locale MAIL_LOCALE = Locale.of("pl", "PL");

    private final ITemplateEngine templateEngine;
    private final String publicBaseUrl;
    private final Clock clock;

    public MailTemplateRenderer(ITemplateEngine templateEngine,
                                @Value("${app.public-base-url}") String publicBaseUrl,
                                Clock clock) {
        this.templateEngine = templateEngine;
        this.publicBaseUrl = publicBaseUrl;
        this.clock = clock;
    }

    public MailContent render(NotificationType type, Map<String, Object> model) {
        Context context = new Context(MAIL_LOCALE, model);
        context.setVariable(PUBLIC_BASE_URL, publicBaseUrl);
        context.setVariable(YEAR, Year.now(clock).getValue());

        String body = templateEngine.process(TEMPLATE_DIRECTORY + type.getTemplate(), context);
        return new MailContent(type.getSubjectPrefix() + model.get(MailModel.TRACKING_NUMBER), body);
    }
}
