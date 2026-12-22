package pl.wolfship.shipping;

import pl.wolfship.shipping.domain.exception.IllegalShipmentStateTransitionException;
import pl.wolfship.shipping.domain.exception.ScanOutOfOrderException;
import pl.wolfship.shipping.domain.model.Shipment;
import pl.wolfship.shipping.domain.model.ShipmentStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.function.Function;
import java.util.stream.Stream;

import static pl.wolfship.support.GeocodingStubs.KRAKOW_POINT;
import static pl.wolfship.support.GeocodingStubs.WARSAW_POINT;
import static pl.wolfship.support.ShipmentBuilder.aShipment;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Named.named;
import static org.junit.jupiter.params.provider.Arguments.arguments;

@DisplayName("Shipment")
class ShipmentTest {

    private static final Instant NOW = Instant.parse("2026-09-24T18:00:00Z");

    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    @Test
    @DisplayName("assigns coordinates to sender and receiver addresses")
    void assignsCoordinatesToAddresses() {
        Shipment shipment = aShipment().build();

        shipment.locate(WARSAW_POINT, KRAKOW_POINT);

        assertThat(shipment.getSenderAddress().coordinates()).isEqualTo(WARSAW_POINT);
        assertThat(shipment.getReceiverAddress().coordinates()).isEqualTo(KRAKOW_POINT);
    }

    static Stream<Arguments> timestampedTransitions() {
        return Stream.of(
                arguments(ShipmentStatus.CREATED, ShipmentStatus.PICKED_UP, named("pickedUpAt", (Function<Shipment, Instant>) Shipment::getPickedUpAt)),
                arguments(ShipmentStatus.OUT_FOR_DELIVERY, ShipmentStatus.DELIVERED, named("deliveredAt", (Function<Shipment, Instant>) Shipment::getDeliveredAt)),
                arguments(ShipmentStatus.CREATED, ShipmentStatus.CANCELLED, named("cancelledAt", (Function<Shipment, Instant>) Shipment::getCancelledAt)));
    }

    @ParameterizedTest(name = "{0} → {1} sets {2}")
    @MethodSource("timestampedTransitions")
    @DisplayName("records the time of a timestamped transition")
    void recordsTransitionTime(ShipmentStatus from, ShipmentStatus to, Function<Shipment, Instant> timestamp) {
        Shipment shipment = aShipment().withStatus(from).build();

        shipment.changeStatus(to, clock);

        assertThat(shipment.getStatus()).isEqualTo(to);
        assertThat(timestamp.apply(shipment)).isEqualTo(NOW);
    }

    @Test
    @DisplayName("rejects illegal transition and keeps state")
    void rejectsIllegalTransitionAndKeepsState() {
        Shipment shipment = aShipment().withStatus(ShipmentStatus.DELIVERED).build();

        assertThatThrownBy(() -> shipment.changeStatus(ShipmentStatus.CANCELLED, clock))
                .isInstanceOf(IllegalShipmentStateTransitionException.class);

        assertThat(shipment.getStatus()).isEqualTo(ShipmentStatus.DELIVERED);
        assertThat(shipment.getCancelledAt()).isNull();
    }

    static Stream<Arguments> scansToIgnore() {
        return Stream.of(
                arguments(named("repeated scan", ShipmentStatus.IN_HUB), 2, 2),
                arguments(named("older scan", ShipmentStatus.IN_HUB), 2, 1),
                arguments(named("scan of cancelled shipment", ShipmentStatus.CANCELLED), 0, 1));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("scansToIgnore")
    @DisplayName("ignores scan that cannot be applied")
    void ignoresScanThatCannotBeApplied(ShipmentStatus status, int lastTaskSequence, int taskSequence) {
        Shipment shipment = aShipment().withStatus(status).withLastTaskSequence(lastTaskSequence).build();

        boolean applied = shipment.applyScan(taskSequence, ShipmentStatus.PICKED_UP, clock);

        assertThat(applied).isFalse();
        assertThat(shipment.getStatus()).isEqualTo(status);
        assertThat(shipment.getLastTaskSequence()).isEqualTo(lastTaskSequence);
    }

    @Test
    @DisplayName("rejects scan after a gap in task sequence and keeps state")
    void rejectsScanAfterGapInTaskSequence() {
        Shipment shipment = aShipment().withStatus(ShipmentStatus.PICKED_UP).withLastTaskSequence(1).build();

        assertThatThrownBy(() -> shipment.applyScan(3, ShipmentStatus.IN_TRANSIT, clock))
                .isInstanceOf(ScanOutOfOrderException.class);

        assertThat(shipment.getStatus()).isEqualTo(ShipmentStatus.PICKED_UP);
        assertThat(shipment.getLastTaskSequence()).isEqualTo(1);
    }

    @Test
    @DisplayName("marks active shipment as delayed only once")
    void marksActiveShipmentAsDelayedOnlyOnce() {
        Shipment shipment = aShipment().withStatus(ShipmentStatus.IN_TRANSIT).build();

        assertThat(shipment.markDelayed(clock)).isTrue();
        assertThat(shipment.markDelayed(Clock.offset(clock, Duration.ofHours(1)))).isFalse();

        assertThat(shipment.getDelayedAt()).isEqualTo(NOW);
    }

    @Test
    @DisplayName("refuses to mark delivered shipment as delayed")
    void refusesToMarkDeliveredShipmentAsDelayed() {
        Shipment shipment = aShipment().withStatus(ShipmentStatus.DELIVERED).build();

        assertThatThrownBy(() -> shipment.markDelayed(clock)).isInstanceOf(IllegalStateException.class);
        assertThat(shipment.getDelayedAt()).isNull();
    }
}
