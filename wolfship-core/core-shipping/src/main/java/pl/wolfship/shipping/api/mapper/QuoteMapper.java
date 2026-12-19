package pl.wolfship.shipping.api.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import pl.wolfship.shipping.api.dto.PriceLineResponse;
import pl.wolfship.shipping.api.dto.QuoteResponse;
import pl.wolfship.shipping.domain.model.valueobject.PriceLine;
import pl.wolfship.shipping.domain.model.valueobject.PriceQuote;

@Mapper(componentModel = "spring")
public interface QuoteMapper {

    @Mapping(target = "total", source = "total.amount")
    @Mapping(target = "currency", source = "total.currency")
    QuoteResponse toResponse(PriceQuote quote);

    @Mapping(target = "amount", source = "amount.amount")
    PriceLineResponse toResponse(PriceLine line);
}
