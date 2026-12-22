package pl.wolfship.shipping.api.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import pl.wolfship.shipping.api.dto.PriceLineResponse;
import pl.wolfship.shipping.api.dto.QuoteResponse;
import pl.wolfship.shipping.domain.model.valueobject.PriceLine;
import pl.wolfship.shipping.domain.model.valueobject.PriceQuote;

import java.time.LocalDate;

@Mapper(componentModel = "spring")
public interface QuoteMapper {

    @Mapping(target = "total", source = "quote.total.amount")
    @Mapping(target = "currency", source = "quote.total.currency")
    @Mapping(target = "lines", source = "quote.lines")
    QuoteResponse toResponse(PriceQuote quote, LocalDate promisedDeliveryDate);

    @Mapping(target = "amount", source = "amount.amount")
    PriceLineResponse toResponse(PriceLine line);
}
