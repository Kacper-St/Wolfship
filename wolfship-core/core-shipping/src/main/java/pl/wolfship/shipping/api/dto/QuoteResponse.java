package pl.wolfship.shipping.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record QuoteResponse(List<PriceLineResponse> lines,
                            BigDecimal total,
                            String currency,
                            LocalDate promisedDeliveryDate) {}
