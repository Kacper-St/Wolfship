package pl.wolfship.shipping.domain.model.valueobject;

import pl.wolfship.shipping.domain.model.PriceComponent;

public record PriceLine(PriceComponent component, Money amount) {}
