package com.example.backend.shipping.integration;

import com.example.backend.shipping.domain.exception.GeocodingException;
import com.example.backend.shipping.domain.exception.InvalidAddressException;
import com.example.backend.support.IntegrationTest;
import com.example.backend.support.UserSeeder;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.ResourceAccessException;

import java.util.UUID;
import java.util.stream.Stream;

import static com.example.backend.support.GeocodingStubs.KRAKOW;
import static com.example.backend.support.GeocodingStubs.WARSAW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DisplayName("Shipment access — integration")
class ShipmentAccessIntegrationTest extends IntegrationTest {

    private static final int MAX_PAGE_SIZE = 100;

    @Autowired private UserSeeder userSeeder;

    private String ownerToken;
    private String trackingNumber;

    @BeforeEach
    void createOwnedShipment() {
        ownerToken = registerUser();
        trackingNumber = api.createShipment(ownerToken, WARSAW, KRAKOW).getBody().getTrackingNumber();
    }

    private String registerUser() {
        return api.register("user-" + UUID.randomUUID() + "@test.com");
    }

    @Test
    @DisplayName("stranger cannot view, download label of or cancel someone else's shipment")
    void strangerIsForbidden() {
        String strangerToken = registerUser();

        assertThat(api.getShipment(strangerToken, trackingNumber).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(api.getLabel(strangerToken, trackingNumber).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(api.cancel(strangerToken, trackingNumber).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("admin views someone else's shipment")
    void adminViewsAnyShipment() {
        userSeeder.seedAdmin();
        String adminToken = api.login(UserSeeder.ADMIN_EMAIL, UserSeeder.PASSWORD);

        assertThat(api.getShipment(adminToken, trackingNumber).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("malformed tracking number gives 400, unknown one gives 404")
    void distinguishesMalformedFromUnknownTrackingNumber() {
        assertThat(api.getShipment(ownerToken, "abc").getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(api.getShipment(ownerToken, "WLF-20200101-00000000").getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("rejects polish address with invalid zip code before geocoding")
    void rejectsInvalidPolishZipCodeBeforeGeocoding() {
        clearInvocations(geocodingService);

        assertThat(api.createShipment(ownerToken, WARSAW, KRAKOW, "12345").getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        verifyNoInteractions(geocodingService);
    }

    static Stream<Arguments> geocodingFailures() {
        return Stream.of(
                Arguments.of(new InvalidAddressException("Cannot find coordinates for address"), HttpStatus.BAD_REQUEST),
                Arguments.of(new GeocodingException("Geocoding service is unavailable",
                        new ResourceAccessException("Nominatim unavailable")), HttpStatus.SERVICE_UNAVAILABLE));
    }

    @ParameterizedTest
    @MethodSource("geocodingFailures")
    @DisplayName("maps geocoding failure to its status instead of 500")
    void mapsGeocodingFailureToStatus(RuntimeException failure, HttpStatus expectedStatus) {
        when(geocodingService.geocode(any())).thenThrow(failure);

        assertThat(api.createShipment(ownerToken, WARSAW, KRAKOW).getStatusCode()).isEqualTo(expectedStatus);
    }

    @Test
    @DisplayName("rejects unknown sort property with 400")
    void rejectsUnknownSortProperty() {
        assertThat(api.myShipments(ownerToken, "?sort=foo").getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("lists own shipments newest first by default")
    void listsNewestFirstByDefault() {
        String newerTrackingNumber = api.createShipment(ownerToken, WARSAW, KRAKOW).getBody().getTrackingNumber();

        ResponseEntity<String> page = api.myShipments(ownerToken, "");

        assertThat(page.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(JsonPath.<String>read(page.getBody(), "$.content[0].trackingNumber")).isEqualTo(newerTrackingNumber);
        assertThat(JsonPath.<String>read(page.getBody(), "$.content[1].trackingNumber")).isEqualTo(trackingNumber);
    }

    @Test
    @DisplayName("caps requested page size at 100")
    void capsPageSize() {
        ResponseEntity<String> page = api.myShipments(ownerToken, "?size=500");

        assertThat(page.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(JsonPath.<Integer>read(page.getBody(), "$.size")).isEqualTo(MAX_PAGE_SIZE);
    }
}
