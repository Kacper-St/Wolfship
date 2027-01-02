package pl.wolfship.notification.application;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pl.wolfship.events.DeliveryAttemptFailedEvent;
import pl.wolfship.events.DeliveryCodeIssuedEvent;
import pl.wolfship.events.DeliveryFailureReason;
import pl.wolfship.events.RouteDirection;
import pl.wolfship.events.ShipmentScannedEvent;
import pl.wolfship.events.TaskCompletionStatus;
import pl.wolfship.notification.domain.model.Audience;
import pl.wolfship.notification.domain.model.NotificationType;
import pl.wolfship.notification.mail.MailModel;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("NotificationCommandFactory")
class NotificationCommandFactoryTest {

    private static final String RECEIVER_EMAIL = "receiver@test.com";
    private static final String TRACKING_NUMBER = "WLF-20261216-3F9A1C7E";
    private static final Instant OCCURRED_AT = Instant.parse("2026-12-16T10:00:00Z");

    private final NotificationCommandFactory factory = new NotificationCommandFactory();

    @ParameterizedTest(name = "{0} -> step {1}")
    @CsvSource({
            "PICKED_UP, 0",
            "IN_HUB, 1",
            "OUT_FOR_DELIVERY, 2",
            "DELIVERED, 3"
    })
    @DisplayName("announces each mailed stage to the receiver with its progress step")
    void announcesMailedStage(TaskCompletionStatus status, int reachedStep) {
        assertThat(factory.from(scannedEvent(RouteDirection.OUTBOUND, status))).hasValueSatisfying(command -> {
            assertThat(command.type()).isEqualTo(NotificationType.SHIPMENT_STATUS_CHANGED);
            assertThat(command.audience()).isEqualTo(Audience.RECEIVER);
            assertThat(command.recipient()).isEqualTo(RECEIVER_EMAIL);
            assertThat(command.model()).containsEntry(MailModel.REACHED_STEP, reachedStep);
        });
    }

    @Test
    @DisplayName("does not announce transfers between hubs")
    void skipsTransferBetweenHubs() {
        assertThat(factory.from(scannedEvent(RouteDirection.OUTBOUND, TaskCompletionStatus.IN_TRANSIT))).isEmpty();
    }

    @Test
    @DisplayName("announces only the end of a return, to the sender")
    void announcesOnlyFinishedReturn() {
        assertThat(factory.from(scannedEvent(RouteDirection.RETURN, TaskCompletionStatus.IN_HUB))).isEmpty();
        assertThat(factory.from(scannedEvent(RouteDirection.RETURN, TaskCompletionStatus.RETURNED_TO_SENDER)))
                .hasValueSatisfying(command -> {
                    assertThat(command.type()).isEqualTo(NotificationType.RETURNED_TO_SENDER);
                    assertThat(command.audience()).isEqualTo(Audience.SENDER);
                });
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
            "OUTBOUND, RECEIVER",
            "RETURN, SENDER"
    })
    @DisplayName("announces a failed attempt to the person the shipment was being delivered to")
    void announcesFailedAttempt(RouteDirection direction, Audience audience) {
        DeliveryAttemptFailedEvent event = new DeliveryAttemptFailedEvent(UUID.randomUUID(), OCCURRED_AT,
                UUID.randomUUID(), TRACKING_NUMBER, direction, 5, 1, DeliveryFailureReason.RECIPIENT_ABSENT,
                UUID.randomUUID(), LocalDate.of(2026, 12, 17), false, false, RECEIVER_EMAIL);

        NotificationCommand command = factory.from(event);

        assertThat(command.type()).isEqualTo(NotificationType.DELIVERY_FAILED);
        assertThat(command.audience()).isEqualTo(audience);
        assertThat(command.recipient()).isEqualTo(RECEIVER_EMAIL);
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
            "OUTBOUND, RECEIVER",
            "RETURN, SENDER"
    })
    @DisplayName("sends the delivery code to the person the shipment is being delivered to")
    void sendsDeliveryCode(RouteDirection direction, Audience audience) {
        NotificationCommand command = factory.from(new DeliveryCodeIssuedEvent(UUID.randomUUID(), OCCURRED_AT,
                UUID.randomUUID(), TRACKING_NUMBER, direction, RECEIVER_EMAIL, "048213", LocalDate.of(2026, 12, 16)));

        assertThat(command.type()).isEqualTo(NotificationType.DELIVERY_CODE);
        assertThat(command.audience()).isEqualTo(audience);
        assertThat(command.recipient()).isEqualTo(RECEIVER_EMAIL);
    }

    private static ShipmentScannedEvent scannedEvent(RouteDirection direction, TaskCompletionStatus status) {
        return new ShipmentScannedEvent(UUID.randomUUID(), OCCURRED_AT, UUID.randomUUID(),
                TRACKING_NUMBER, direction, status, 1, UUID.randomUUID(), UUID.randomUUID(),
                "Hub 1", RECEIVER_EMAIL, false);
    }
}
