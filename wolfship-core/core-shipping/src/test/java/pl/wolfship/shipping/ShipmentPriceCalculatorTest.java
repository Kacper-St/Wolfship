package pl.wolfship.shipping;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import pl.wolfship.shipping.application.pricing.PricingProperties;
import pl.wolfship.shipping.application.pricing.ShipmentPriceCalculator;
import pl.wolfship.shipping.domain.exception.DeclaredValueLimitExceededException;
import pl.wolfship.shipping.domain.exception.ShipmentWeightLimitExceededException;
import pl.wolfship.shipping.domain.model.ServiceLevel;
import pl.wolfship.shipping.domain.model.ShipmentSize;
import pl.wolfship.shipping.domain.model.valueobject.Weight;

import java.math.BigDecimal;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Named.named;
import static org.junit.jupiter.params.provider.Arguments.arguments;

@DisplayName("ShipmentPriceCalculator")
class ShipmentPriceCalculatorTest {

    private static final Weight ONE_KG = new Weight(1_000);

    private final ShipmentPriceCalculator calculator = new ShipmentPriceCalculator(new PricingProperties(
            "PLN",
            Map.of(
                    ShipmentSize.S, new BigDecimal("15.00"),
                    ShipmentSize.M, new BigDecimal("20.00"),
                    ShipmentSize.L, new BigDecimal("30.00"),
                    ShipmentSize.XL, new BigDecimal("50.00")),
            new BigDecimal("15.00"),
            new PricingProperties.Insurance(
                    new BigDecimal("500.00"),
                    new BigDecimal("0.01"),
                    new BigDecimal("2.00"),
                    new BigDecimal("5000.00"))));

    @ParameterizedTest(name = "{0} with declared value {1} costs {2}")
    @CsvSource({
            "STANDARD,        , 20.00",
            "EXPRESS,         , 35.00",
            "STANDARD,  500.00, 20.00",
            "STANDARD,  600.00, 22.00",
            "STANDARD, 1234.56, 27.35"
    })
    @DisplayName("adds express surcharge and insurance above free coverage to the base price")
    void calculatesTotalPrice(ServiceLevel serviceLevel, BigDecimal declaredValue, BigDecimal expectedTotal) {
        assertThat(calculator.calculate(ShipmentSize.M, ONE_KG, serviceLevel, declaredValue).total().amount())
                .isEqualByComparingTo(expectedTotal);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rejectedShipments")
    @DisplayName("rejects shipments breaking pricing limits")
    void rejectsShipmentsBreakingLimits(ShipmentSize size, Weight weight, BigDecimal declaredValue,
                                        Class<? extends RuntimeException> expectedException) {
        assertThatThrownBy(() -> calculator.calculate(size, weight, ServiceLevel.STANDARD, declaredValue))
                .isInstanceOf(expectedException);
    }

    static Stream<Arguments> rejectedShipments() {
        return Stream.of(
                arguments(named("6 kg in size S", ShipmentSize.S), new Weight(6_000), null,
                        ShipmentWeightLimitExceededException.class),
                arguments(named("declared value above 5000", ShipmentSize.M), ONE_KG, new BigDecimal("5000.01"),
                        DeclaredValueLimitExceededException.class));
    }
}
