package pl.wolfship.shipping.api.dto;

import pl.wolfship.shipping.domain.model.PriceComponent;

import java.math.BigDecimal;

public record PriceLineResponse(PriceComponent component, BigDecimal amount) {}
