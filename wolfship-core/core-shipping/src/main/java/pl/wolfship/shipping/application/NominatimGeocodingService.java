package pl.wolfship.shipping.application;

import pl.wolfship.shipping.domain.exception.GeocodingException;
import pl.wolfship.shipping.domain.exception.InvalidAddressException;
import pl.wolfship.shipping.domain.model.valueobject.Address;
import pl.wolfship.shipping.domain.model.valueobject.GeoPoint;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/**
 * {@link GeocodingService} backed by the Nominatim (OpenStreetMap) search API. Results are cached per address,
 * because Nominatim limits request rates. Transient network failures are retried with backoff;
 * client errors (4xx) are not retried.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NominatimGeocodingService implements GeocodingService {

    private final RestClient nominatimRestClient;

    @Retryable(
            includes = RestClientException.class,
            excludes = HttpClientErrorException.class,
            maxRetries = 2,
            delayString = "${app.geocoding.retry.delay:1s}",
            multiplier = 2
    )
    @Cacheable(value = "geocoding", key = "#address.street() + ':' + #address.houseNumber() + ':' "
            + "+ #address.city() + ':' + #address.zipCode() + ':' + #address.country()")

    @Override
    public GeoPoint geocode(Address address) {
        List<Map<String, Object>> results = search(buildQuery(address));

        if (results == null || results.isEmpty()) {
            log.warn("Geocoding found no coordinates for address");
            throw new InvalidAddressException("Cannot find coordinates for address");
        }

        Map<String, Object> result = results.get(0);
        double lat = Double.parseDouble(result.get("lat").toString());
        double lon = Double.parseDouble(result.get("lon").toString());

        log.info("Geocoding successful: lat={}, lon={}", lat, lon);

        return new GeoPoint(lat, lon);
    }

    private List<Map<String, Object>> search(String query) {
        try {
            return nominatimRestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/search")
                            .queryParam("q", query)
                            .queryParam("format", "json")
                            .queryParam("limit", 1)
                            .build())
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
        } catch (RestClientException e) {
            throw new GeocodingException("Geocoding service is unavailable", e);
        }
    }

    private String buildQuery(Address address) {
        return String.format("%s %s, %s, %s, %s",
                address.street(), address.houseNumber(), address.zipCode(), address.city(), address.country());
    }
}