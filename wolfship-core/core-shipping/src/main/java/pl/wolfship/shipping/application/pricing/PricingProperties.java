package pl.wolfship.shipping.application.pricing;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
import pl.wolfship.shipping.domain.model.ShipmentSize;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Map;

@Validated
@ConfigurationProperties("app.pricing")
public record PricingProperties(
        @NotBlank String currency,
        @NotNull Map<ShipmentSize, BigDecimal> basePrices,
        @NotNull @Positive BigDecimal expressSurcharge,
        @NotNull @Valid Insurance insurance
) {
    public PricingProperties {
        if (basePrices == null || !basePrices.keySet().containsAll(Arrays.asList(ShipmentSize.values()))) {
            throw new IllegalArgumentException("Base prices must cover every shipment size");
        }
        if (basePrices.values().stream().anyMatch(price -> price.signum() <= 0)) {
            throw new IllegalArgumentException("Base prices must be positive");
        }
        basePrices = Map.copyOf(basePrices);
    }

    public record Insurance(
            @NotNull @Positive BigDecimal freeCoverage,
            @NotNull @Positive BigDecimal rate,
            @NotNull @Positive BigDecimal minimumFee,
            @NotNull @Positive BigDecimal maxDeclaredValue
    ) {}
}
