package pl.wolfship.notification.application;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pl.wolfship.events.RouteDirection;
import pl.wolfship.events.ShipmentScannedEvent;
import pl.wolfship.events.TaskCompletionStatus;
import pl.wolfship.notification.domain.model.Audience;
import pl.wolfship.notification.domain.model.NotificationType;
import pl.wolfship.notification.mail.MailModel;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("NotificationCommandFactory")
class NotificationCommandFactoryTest {

    private static final String RECEIVER_EMAIL = "receiver@test.com";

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
        assertThat(factory.from(scannedEvent(status))).hasValueSatisfying(command -> {
            assertThat(command.type()).isEqualTo(NotificationType.SHIPMENT_STATUS_CHANGED);
            assertThat(command.audience()).isEqualTo(Audience.RECEIVER);
            assertThat(command.recipient()).isEqualTo(RECEIVER_EMAIL);
            assertThat(command.model()).containsEntry(MailModel.REACHED_STEP, reachedStep);
        });
    }

    @Test
    @DisplayName("does not announce transfers between hubs")
    void skipsTransferBetweenHubs() {
        assertThat(factory.from(scannedEvent(TaskCompletionStatus.IN_TRANSIT))).isEmpty();
    }

    private static ShipmentScannedEvent scannedEvent(TaskCompletionStatus status) {
        return new ShipmentScannedEvent(UUID.randomUUID(), Instant.parse("2026-12-16T10:00:00Z"), UUID.randomUUID(),
                "WLF-20261216-3F9A1C7E", RouteDirection.OUTBOUND, status, 1, UUID.randomUUID(), UUID.randomUUID(),
                "Hub 1", RECEIVER_EMAIL);
    }
}
