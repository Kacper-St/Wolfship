package pl.wolfship.shipping;

import pl.wolfship.events.StopAddress;
import pl.wolfship.shipping.domain.model.ShipmentStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static pl.wolfship.shipping.domain.model.ShipmentStatus.CANCELLED;
import static pl.wolfship.shipping.domain.model.ShipmentStatus.CREATED;
import static pl.wolfship.shipping.domain.model.ShipmentStatus.DELIVERED;
import static pl.wolfship.shipping.domain.model.ShipmentStatus.DELIVERY_FAILED;
import static pl.wolfship.shipping.domain.model.ShipmentStatus.IN_HUB;
import static pl.wolfship.shipping.domain.model.ShipmentStatus.IN_TRANSIT;
import static pl.wolfship.shipping.domain.model.ShipmentStatus.OUT_FOR_DELIVERY;
import static pl.wolfship.shipping.domain.model.ShipmentStatus.PICKED_UP;
import static pl.wolfship.shipping.domain.model.ShipmentStatus.RETURNED_TO_SENDER;
import static pl.wolfship.shipping.domain.model.ShipmentStatus.RETURNING_TO_SENDER;
import static pl.wolfship.shipping.domain.model.ShipmentStatus.ROUTING_FAILED;
import static java.util.Map.entry;
import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ShipmentStatus")
class ShipmentStatusTest {

    private static final Map<ShipmentStatus, Set<ShipmentStatus>> ALLOWED_TRANSITIONS = Map.ofEntries(
            entry(CREATED, EnumSet.of(PICKED_UP, CANCELLED, ROUTING_FAILED)),
            entry(ROUTING_FAILED, EnumSet.of(CANCELLED)),
            entry(PICKED_UP, EnumSet.of(IN_HUB)),
            entry(IN_HUB, EnumSet.of(IN_TRANSIT, OUT_FOR_DELIVERY)),
            entry(IN_TRANSIT, EnumSet.of(IN_TRANSIT, IN_HUB, OUT_FOR_DELIVERY)),
            entry(OUT_FOR_DELIVERY, EnumSet.of(DELIVERED, DELIVERY_FAILED, RETURNING_TO_SENDER)),
            entry(DELIVERY_FAILED, EnumSet.of(OUT_FOR_DELIVERY, RETURNING_TO_SENDER)),
            entry(RETURNING_TO_SENDER, EnumSet.of(RETURNED_TO_SENDER)),
            entry(DELIVERED, EnumSet.noneOf(ShipmentStatus.class)),
            entry(RETURNED_TO_SENDER, EnumSet.noneOf(ShipmentStatus.class)),
            entry(CANCELLED, EnumSet.noneOf(ShipmentStatus.class)));

    private static final Map<StopAddress, Set<ShipmentStatus>> STATUSES_EXPOSING_STOP = Map.of(
            StopAddress.SENDER, EnumSet.of(CREATED, RETURNING_TO_SENDER),
            StopAddress.RECEIVER, EnumSet.of(
                    CREATED, PICKED_UP, IN_HUB, IN_TRANSIT, OUT_FOR_DELIVERY, DELIVERY_FAILED));

    static List<Arguments> allStatusPairs() {
        List<Arguments> pairs = new ArrayList<>();
        for (ShipmentStatus from : ShipmentStatus.values()) {
            for (ShipmentStatus to : ShipmentStatus.values()) {
                pairs.add(Arguments.of(from, to, ALLOWED_TRANSITIONS.get(from).contains(to)));
            }
        }
        return pairs;
    }

    @ParameterizedTest(name = "{0} -> {1} allowed: {2}")
    @MethodSource("allStatusPairs")
    @DisplayName("allows only transitions from the status machine table")
    void allowsOnlyTransitionsFromTable(ShipmentStatus from, ShipmentStatus to, boolean expected) {
        assertThat(from.canTransitionTo(to)).isEqualTo(expected);
    }

    @ParameterizedTest
    @EnumSource(ShipmentStatus.class)
    @DisplayName("exposes a stop only while the courier still has to visit it")
    void exposesStopOnlyWhileNeeded(ShipmentStatus status) {
        STATUSES_EXPOSING_STOP.forEach((stop, exposingStatuses) ->
                assertThat(status.exposesStop(stop)).as("%s in %s", stop, status)
                        .isEqualTo(exposingStatuses.contains(status)));
    }

    @ParameterizedTest
    @EnumSource(value = ShipmentStatus.class, names = {"DELIVERED", "RETURNED_TO_SENDER", "CANCELLED"})
    @DisplayName("final statuses have no outgoing transitions")
    void finalStatusesHaveNoTransitions(ShipmentStatus finalStatus) {
        for (ShipmentStatus target : ShipmentStatus.values()) {
            assertThat(finalStatus.canTransitionTo(target)).as("%s -> %s", finalStatus, target).isFalse();
        }
    }
}
