package pl.wolfship.notifications.application;

import pl.wolfship.notifications.domain.model.NotificationStatus;
import pl.wolfship.notifications.infrastructure.EmailService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Builds and sends e-mail notifications to shipment receivers. Links in messages point to the public base URL
 * of the application ({@code app.public-base-url}).
 */
@Slf4j
@Service
public class NotificationService {

    private final EmailService emailService;
    private final String publicBaseUrl;

    public NotificationService(EmailService emailService,
                               @Value("${app.public-base-url}") String publicBaseUrl) {
        this.emailService = emailService;
        this.publicBaseUrl = publicBaseUrl;
    }

    /**
     * Informs the receiver that the shipment was accepted, with links to the label and the tracking history.
     *
     * @param to             receiver e-mail address
     * @param trackingNumber public tracking number of the shipment
     * @param labelUrl       storage key of the label; the message links to the label endpoint instead
     */
    public void notifyShipmentCreated(String to, String trackingNumber, String labelUrl) {
        log.info("Sending shipment created notification to: {}", to);

        String subject = "Wolfship — paczka przyjęta: " + trackingNumber;
        String body = """
                <h2>Paczka przyjęta w systemie</h2>
                <p>Numer śledzenia: <strong>%s</strong></p>
                <p>Pobierz etykietę:
                <a href="%s/api/v1/shipments/%s/label">
                Pobierz PDF</a></p>
                <p>Śledź paczkę:
                <a href="%s/api/v1/tracking/%s/history">
                Historia przesyłki</a></p>
                """.formatted(trackingNumber, publicBaseUrl, trackingNumber, publicBaseUrl, trackingNumber);

        emailService.sendEmail(to, subject, body);
    }

    /**
     * Informs the receiver about a new stage of the shipment.
     *
     * @param to             receiver e-mail address
     * @param trackingNumber public tracking number of the shipment
     * @param status         stage the shipment reached
     * @param description    human-readable description of the stage
     */
    public void notifyStatusChanged(String to, String trackingNumber, NotificationStatus status, String description) {
        log.info("Sending status update notification to: {} status: {}", to, status);

        String subject = "Wolfship — aktualizacja paczki: " + trackingNumber;
        String body = """
                <h2>Status paczki zaktualizowany</h2>
                <p>Numer śledzenia: <strong>%s</strong></p>
                <p>Aktualny status: <strong>%s</strong></p>
                <p>%s</p>
                <p>Śledź paczkę:
                <a href="%s/api/v1/tracking/%s/history">
                Historia przesyłki</a></p>
                """.formatted(trackingNumber, status.name(),
                description, publicBaseUrl, trackingNumber);

        emailService.sendEmail(to, subject, body);
    }

    /**
     * Informs the receiver that the shipment was cancelled.
     *
     * @param to             receiver e-mail address
     * @param trackingNumber public tracking number of the shipment
     */
    public void notifyShipmentCancelled(String to, String trackingNumber) {
        log.info("Sending cancellation notification to: {}", to);

        String subject = "Wolfship — paczka anulowana: " + trackingNumber;
        String body = """
                <h2>Paczka anulowana</h2>
                <p>Numer śledzenia: <strong>%s</strong></p>
                <p>Twoja paczka została anulowana.</p>
                <p>W razie pytań skontaktuj się z nami.</p>
                """.formatted(trackingNumber);

        emailService.sendEmail(to, subject, body);
    }
}
