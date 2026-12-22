package pl.wolfship.shipping.application.pricing;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import pl.wolfship.shipping.domain.exception.DeclaredValueLimitExceededException;
import pl.wolfship.shipping.domain.exception.ShipmentWeightLimitExceededException;
import pl.wolfship.shipping.domain.model.PriceComponent;
import pl.wolfship.shipping.domain.model.ServiceLevel;
import pl.wolfship.shipping.domain.model.ShipmentSize;
import pl.wolfship.shipping.domain.model.valueobject.Money;
import pl.wolfship.shipping.domain.model.valueobject.PriceLine;
import pl.wolfship.shipping.domain.model.valueobject.PriceQuote;
import pl.wolfship.shipping.domain.model.valueobject.Weight;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class ShipmentPriceCalculator {

    private final PricingProperties pricing;

    /**
     * Prices a shipment with the flat domestic tariff: the base price of the size, a surcharge for express
     * delivery and an insurance fee for the part of the declared value above the free coverage, never lower
     * than the minimum fee.
     *
     * @param size          parcel size
     * @param weight        parcel weight
     * @param serviceLevel  delivery speed
     * @param declaredValue declared value for insurance, or {@code null} when none is declared
     * @return the price lines and their total
     * @throws ShipmentWeightLimitExceededException if the weight exceeds the limit of the size
     * @throws DeclaredValueLimitExceededException  if the declared value exceeds the insurable maximum
     */
    public PriceQuote calculate(ShipmentSize size, Weight weight, ServiceLevel serviceLevel, BigDecimal declaredValue) {
        validate(size, weight, declaredValue);

        List<PriceLine> lines = new ArrayList<>();
        lines.add(new PriceLine(PriceComponent.BASE, money(pricing.basePrices().get(size))));
        if (serviceLevel == ServiceLevel.EXPRESS) {
            lines.add(new PriceLine(PriceComponent.EXPRESS, money(pricing.expressSurcharge())));
        }
        if (declaredValue != null && declaredValue.compareTo(pricing.insurance().freeCoverage()) > 0) {
            lines.add(new PriceLine(PriceComponent.INSURANCE, insuranceFee(declaredValue)));
        }

        return new PriceQuote(lines, total(lines));
    }

    private void validate(ShipmentSize size, Weight weight, BigDecimal declaredValue) {
        if (!size.accepts(weight)) {
            throw new ShipmentWeightLimitExceededException(size.name(), weight.grams(), size.getMaxWeight().grams());
        }
        BigDecimal maxDeclaredValue = pricing.insurance().maxDeclaredValue();
        if (declaredValue != null && declaredValue.compareTo(maxDeclaredValue) > 0) {
            throw new DeclaredValueLimitExceededException(declaredValue, maxDeclaredValue);
        }
    }

    private Money insuranceFee(BigDecimal declaredValue) {
        PricingProperties.Insurance insurance = pricing.insurance();
        BigDecimal fee = declaredValue.subtract(insurance.freeCoverage()).multiply(insurance.rate());
        return money(fee.max(insurance.minimumFee()));
    }

    private Money total(List<PriceLine> lines) {
        Money total = lines.getFirst().amount();
        for (PriceLine line : lines.subList(1, lines.size())) {
            total = total.add(line.amount());
        }
        return total;
    }

    private Money money(BigDecimal amount) {
        return new Money(amount, pricing.currency());
    }
}
