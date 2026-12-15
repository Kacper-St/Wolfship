package pl.wolfship.notification.mail;

import pl.wolfship.notification.domain.model.NotificationType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class MailTemplateRenderer {

    private final String publicBaseUrl;

    public MailTemplateRenderer(@Value("${app.public-base-url}") String publicBaseUrl) {
        this.publicBaseUrl = publicBaseUrl;
    }

    public MailContent render(NotificationType type, Map<String, Object> model) {
        String trackingNumber = String.valueOf(model.get(MailModel.TRACKING_NUMBER));
        String body = switch (type) {
            case SHIPMENT_CREATED -> shipmentCreatedBody(trackingNumber);
            case SHIPMENT_STATUS_CHANGED -> statusChangedBody(trackingNumber, model.get(MailModel.STATUS),
                    model.get(MailModel.DESCRIPTION));
            case SHIPMENT_CANCELLED -> shipmentCancelledBody(trackingNumber);
        };
        return new MailContent(type.getSubjectPrefix() + trackingNumber, body);
    }

    private String shipmentCreatedBody(String trackingNumber) {
        return """
                <h2>Paczka przyjęta w systemie</h2>
                <p>Numer śledzenia: <strong>%s</strong></p>
                <p>Pobierz etykietę:
                <a href="%s/api/v1/shipments/%s/label">
                Pobierz PDF</a></p>
                <p>Śledź paczkę:
                <a href="%s/api/v1/tracking/%s/history">
                Historia przesyłki</a></p>
                """.formatted(trackingNumber, publicBaseUrl, trackingNumber, publicBaseUrl, trackingNumber);
    }

    private String statusChangedBody(String trackingNumber, Object status, Object description) {
        return """
                <h2>Status paczki zaktualizowany</h2>
                <p>Numer śledzenia: <strong>%s</strong></p>
                <p>Aktualny status: <strong>%s</strong></p>
                <p>%s</p>
                <p>Śledź paczkę:
                <a href="%s/api/v1/tracking/%s/history">
                Historia przesyłki</a></p>
                """.formatted(trackingNumber, status, description, publicBaseUrl, trackingNumber);
    }

    private String shipmentCancelledBody(String trackingNumber) {
        return """
                <h2>Paczka anulowana</h2>
                <p>Numer śledzenia: <strong>%s</strong></p>
                <p>Twoja paczka została anulowana.</p>
                <p>W razie pytań skontaktuj się z nami.</p>
                """.formatted(trackingNumber);
    }
}
