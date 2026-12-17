package pl.wolfship.shipping.application;

import pl.wolfship.shipping.domain.exception.GeocodingException;
import pl.wolfship.shipping.domain.exception.InvalidAddressException;
import pl.wolfship.shipping.domain.model.valueobject.Address;
import pl.wolfship.shipping.domain.model.valueobject.GeoPoint;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * {@link GeocodingService} backed by the Nominatim (OpenStreetMap) search API. Results are cached per address,
 * because Nominatim limits request rates. Searches run behind a circuit breaker: after repeated failures it opens
 * and further addresses fail at once with {@link GeocodingException} instead of waiting for timeouts and retries.
 * An address Nominatim does not know is a successful search, so it never opens the breaker.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NominatimGeocodingService implements GeocodingService {

    private static final String CIRCUIT_BREAKER_ID = "nominatim";

    private final NominatimClient nominatimClient;
    private final CircuitBreakerFactory<?, ?> circuitBreakerFactory;

    @Cacheable(value = "geocoding", key = "#address.street() + ':' + #address.houseNumber() + ':' "
            + "+ #address.city() + ':' + #address.zipCode() + ':' + #address.country()")
    @Override
    public GeoPoint geocode(Address address) {
        List<Map<String, Object>> results = circuitBreakerFactory.create(CIRCUIT_BREAKER_ID)
                .run(() -> nominatimClient.search(buildQuery(address)), this::rethrowAsGeocodingException);

        if (results == null || results.isEmpty()) {
            log.warn("Geocoding found no coordinates for address");
            throw new InvalidAddressException("Cannot find coordinates for address");
        }

        Map<String, Object> result = results.get(0);
        double lat = Double.parseDouble(result.get("lat").toString());
        double lon = Double.parseDouble(result.get("lon").toString());

        log.info("Geocoding successful");

        return new GeoPoint(lat, lon);
    }

    private <T> T rethrowAsGeocodingException(Throwable failure) {
        if (failure instanceof GeocodingException geocodingException) {
            throw geocodingException;
        }
        throw new GeocodingException("Geocoding service is unavailable", failure);
    }

    private String buildQuery(Address address) {
        return String.format("%s %s, %s, %s, %s",
                address.street(), address.houseNumber(), address.zipCode(), address.city(), address.country());
    }
}
