package pl.wolfship.notifications.application;

import pl.wolfship.notifications.domain.model.NotificationStatus;
import pl.wolfship.notifications.domain.repository.ProcessedEventRepository;
import pl.wolfship.notifications.infrastructure.EmailService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/**
 * Builds and sends e-mail notifications to shipment receivers. Links in messages point to the public base URL
 * of the application ({@code app.public-base-url}). Each notification is sent once per event: the event id
 * is recorded in the same transaction, so a repeated delivery is skipped and a failed send is not.
 */
@Slf4j
@Service
public class NotificationService {

    private final EmailService emailService;
    private final ProcessedEventRepository processedEventRepository;
    private final Clock clock;
    private final String publicBaseUrl;

    public NotificationService(EmailService emailService,
                               ProcessedEventRepository processedEventRepository,
                               Clock clock,
                               @Value("${app.public-base-url}") String publicBaseUrl) {
        this.emailService = emailService;
        this.processedEventRepository = processedEventRepository;
        this.clock = clock;
        this.publicBaseUrl = publicBaseUrl;
    }

    /**
     * Informs the receiver that the shipment was accepted, with links to the label and the tracking history.
     *
     * @param eventId        identifier of the event that triggered the notification
     * @param to             receiver e-mail address
     * @param trackingNumber public tracking number of the shipment
     */
    @Transactional
    public void notifyShipmentCreated(UUID eventId, String to, String trackingNumber) {
        if (isAlreadyProcessed(eventId)) {
            return;
        }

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
     * @param eventId        identifier of the event that triggered the notification
     * @param to             receiver e-mail address
     * @param trackingNumber public tracking number of the shipment
     * @param status         stage the shipment reached
     * @param description    human-readable description of the stage
     */
    @Transactional
    public void notifyStatusChanged(UUID eventId, String to, String trackingNumber, NotificationStatus status,
                                    String description) {
        if (isAlreadyProcessed(eventId)) {
            return;
        }
        log.info("Sending status update notification for: {} status: {}", trackingNumber, status);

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
     * @param eventId        identifier of the event that triggered the notification
     * @param to             receiver e-mail address
     * @param trackingNumber public tracking number of the shipment
     */
    @Transactional
    public void notifyShipmentCancelled(UUID eventId, String to, String trackingNumber) {
        if (isAlreadyProcessed(eventId)) {
            return;
        }

        String subject = "Wolfship — paczka anulowana: " + trackingNumber;
        String body = """
                <h2>Paczka anulowana</h2>
                <p>Numer śledzenia: <strong>%s</strong></p>
                <p>Twoja paczka została anulowana.</p>
                <p>W razie pytań skontaktuj się z nami.</p>
                """.formatted(trackingNumber);

        emailService.sendEmail(to, subject, body);
    }

    private boolean isAlreadyProcessed(UUID eventId) {
        boolean alreadyProcessed = processedEventRepository.markProcessed(eventId, Instant.now(clock)) == 0;
        if (alreadyProcessed) {
            log.debug("Skipping already processed event: {}", eventId);
        }
        return alreadyProcessed;
    }
}
