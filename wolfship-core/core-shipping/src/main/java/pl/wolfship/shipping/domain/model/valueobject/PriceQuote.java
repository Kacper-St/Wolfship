package pl.wolfship.shipping.domain.model.valueobject;

import java.util.List;

public record PriceQuote(List<PriceLine> lines, Money total) {

    public PriceQuote {
        lines = List.copyOf(lines);
    }
}
