package pl.wolfship.shipping.application;

import pl.wolfship.shipping.domain.exception.GeocodingException;
import lombok.RequiredArgsConstructor;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.Map;

/**
 * Calls the Nominatim search API. Kept apart from {@link NominatimGeocodingService}, because retries run
 * through a proxy and must sit inside its circuit breaker: the breaker judges a whole search with all its retries.
 * Transient network failures are retried with backoff; client errors (4xx) are not retried.
 */
@Component
@RequiredArgsConstructor
public class NominatimClient {

    private final RestClient nominatimRestClient;

    @Retryable(
            includes = RestClientException.class,
            excludes = HttpClientErrorException.class,
            maxRetries = 2,
            delayString = "${app.geocoding.retry.delay:1s}",
            multiplier = 2
    )
    List<Map<String, Object>> search(String query) {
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
}
