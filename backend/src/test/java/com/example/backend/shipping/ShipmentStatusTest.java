package com.example.backend.shipping;

import com.example.backend.shipping.domain.model.ShipmentStatus;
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

import static com.example.backend.shipping.domain.model.ShipmentStatus.CANCELLED;
import static com.example.backend.shipping.domain.model.ShipmentStatus.CREATED;
import static com.example.backend.shipping.domain.model.ShipmentStatus.DELIVERED;
import static com.example.backend.shipping.domain.model.ShipmentStatus.IN_HUB;
import static com.example.backend.shipping.domain.model.ShipmentStatus.IN_TRANSIT;
import static com.example.backend.shipping.domain.model.ShipmentStatus.OUT_FOR_DELIVERY;
import static com.example.backend.shipping.domain.model.ShipmentStatus.PICKED_UP;
import static com.example.backend.shipping.domain.model.ShipmentStatus.ROUTING_FAILED;
import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ShipmentStatus")
class ShipmentStatusTest {

    private static final Map<ShipmentStatus, Set<ShipmentStatus>> ALLOWED_TRANSITIONS = Map.of(
            CREATED, EnumSet.of(PICKED_UP, CANCELLED, ROUTING_FAILED),
            ROUTING_FAILED, EnumSet.of(CANCELLED),
            PICKED_UP, EnumSet.of(IN_HUB),
            IN_HUB, EnumSet.of(IN_TRANSIT, OUT_FOR_DELIVERY),
            IN_TRANSIT, EnumSet.of(IN_TRANSIT, IN_HUB, OUT_FOR_DELIVERY),
            OUT_FOR_DELIVERY, EnumSet.of(DELIVERED),
            DELIVERED, EnumSet.noneOf(ShipmentStatus.class),
            CANCELLED, EnumSet.noneOf(ShipmentStatus.class));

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
    @EnumSource(value = ShipmentStatus.class, names = {"DELIVERED", "CANCELLED"})
    @DisplayName("final statuses have no outgoing transitions")
    void finalStatusesHaveNoTransitions(ShipmentStatus finalStatus) {
        for (ShipmentStatus target : ShipmentStatus.values()) {
            assertThat(finalStatus.canTransitionTo(target)).as("%s -> %s", finalStatus, target).isFalse();
        }
    }
}
