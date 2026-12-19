package pl.wolfship.shipping.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pl.wolfship.shipping.api.dto.QuoteRequest;
import pl.wolfship.shipping.api.dto.QuoteResponse;
import pl.wolfship.shipping.api.mapper.QuoteMapper;
import pl.wolfship.shipping.application.pricing.ShipmentPriceCalculator;
import pl.wolfship.shipping.domain.model.valueobject.PriceQuote;
import pl.wolfship.shipping.domain.model.valueobject.Weight;

@Service
@RequiredArgsConstructor
public class QuoteService {

    private final ShipmentPriceCalculator priceCalculator;
    private final QuoteMapper quoteMapper;

    /**
     * Prices a shipment before it is created, with the same calculation as shipment creation, so the quoted
     * total is the price the sender pays.
     *
     * @param request validated parcel parameters
     * @return the price lines and their total
     * @throws pl.wolfship.shipping.domain.exception.ShipmentWeightLimitExceededException if the weight exceeds the size limit
     * @throws pl.wolfship.shipping.domain.exception.DeclaredValueLimitExceededException if the declared value is too high
     */
    public QuoteResponse quote(QuoteRequest request) {
        PriceQuote quote = priceCalculator.calculate(
                request.size(),
                new Weight(request.weightGrams()),
                request.serviceLevel(),
                request.declaredValue()
        );
        return quoteMapper.toResponse(quote);
    }
}
