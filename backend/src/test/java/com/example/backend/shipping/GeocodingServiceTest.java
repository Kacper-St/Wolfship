package com.example.backend.shipping;

import com.example.backend.common.config.CacheConfig;
import com.example.backend.shipping.application.GeocodingService;
import com.example.backend.shipping.application.GeocodingServiceImpl;
import com.example.backend.shipping.domain.exception.GeocodingException;
import com.example.backend.shipping.domain.exception.InvalidAddressException;
import com.example.backend.shipping.domain.model.valueobject.Address;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.resilience.annotation.EnableResilientMethods;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;

import java.util.stream.Stream;

import static com.example.backend.support.AddressBuilder.anAddress;
import static com.example.backend.support.GeocodingStubs.BERLIN;
import static com.example.backend.support.GeocodingStubs.KRAKOW;
import static com.example.backend.support.GeocodingStubs.KRAKOW_POINT;
import static com.example.backend.support.GeocodingStubs.WARSAW;
import static com.example.backend.support.GeocodingStubs.WARSAW_POINT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@SpringJUnitConfig(GeocodingServiceTest.GeocodingTestConfiguration.class)
@TestPropertySource(properties = "app.geocoding.retry.delay=1ms")
@DisplayName("GeocodingService")
class GeocodingServiceTest {

    private static final int MAX_ATTEMPTS = 3;

    @Configuration
    @EnableCaching(proxyTargetClass = true)
    @EnableResilientMethods
    @Import({GeocodingServiceImpl.class, CacheConfig.class})
    static class GeocodingTestConfiguration {

        @Bean
        RestClient.Builder restClientBuilder() {
            return RestClient.builder().baseUrl("http://nominatim.test");
        }

        @Bean
        MockRestServiceServer nominatimServer(RestClient.Builder restClientBuilder) {
            return MockRestServiceServer.bindTo(restClientBuilder).build();
        }

        @Bean
        RestClient nominatimRestClient(RestClient.Builder restClientBuilder, MockRestServiceServer nominatimServer) {
            return restClientBuilder.build();
        }
    }

    @Autowired private GeocodingService geocodingService;
    @Autowired private MockRestServiceServer nominatimServer;

    @AfterEach
    void resetServer() {
        nominatimServer.reset();
    }

    @Test
    @DisplayName("asks once for the same location of different recipients")
    void reusesCoordinatesOfSameLocation() {
        expectCoordinates("Warszawa", "52.2297", "21.0122");
        expectCoordinates("Krak", "50.0614", "19.9366");
        Address warsaw = anAddress().withCity(WARSAW).withEmail("first@test.com").build();
        Address sameLocation = anAddress().withCity(WARSAW).withEmail("second@test.com").build();
        Address krakow = anAddress().withCity(KRAKOW).build();

        assertThat(geocodingService.geocode(warsaw)).isEqualTo(WARSAW_POINT);
        assertThat(geocodingService.geocode(sameLocation)).isEqualTo(WARSAW_POINT);
        assertThat(geocodingService.geocode(krakow)).isEqualTo(KRAKOW_POINT);

        nominatimServer.verify();
    }

    @Test
    @DisplayName("gives up after three failed attempts")
    void givesUpAfterThreeFailedAttempts() {
        nominatimServer.expect(times(MAX_ATTEMPTS), requestTo(containsString(BERLIN))).andRespond(withServerError());

        assertThatThrownBy(() -> geocodingService.geocode(anAddress().withCity(BERLIN).build()))
                .isInstanceOf(GeocodingException.class);

        nominatimServer.verify();
    }

    static Stream<Arguments> nonRetryableResponses() {
        return Stream.of(
                Arguments.of(withBadRequest(), GeocodingException.class),
                Arguments.of(withSuccess("[]", MediaType.APPLICATION_JSON), InvalidAddressException.class));
    }

    @ParameterizedTest
    @MethodSource("nonRetryableResponses")
    @DisplayName("does not retry client error or missing address")
    void doesNotRetryClientErrorOrMissingAddress(ResponseCreator response, Class<? extends Exception> expected) {
        nominatimServer.expect(once(), requestTo(containsString(BERLIN))).andRespond(response);

        assertThatThrownBy(() -> geocodingService.geocode(anAddress().withCity(BERLIN).build()))
                .isInstanceOf(expected);

        nominatimServer.verify();
    }

    private void expectCoordinates(String cityInQuery, String latitude, String longitude) {
        nominatimServer.expect(once(), requestTo(containsString(cityInQuery)))
                .andRespond(withSuccess("""
                        [{"lat": "%s", "lon": "%s"}]
                        """.formatted(latitude, longitude), MediaType.APPLICATION_JSON));
    }
}
