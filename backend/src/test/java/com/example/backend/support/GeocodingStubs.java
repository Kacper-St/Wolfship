package com.example.backend.support;

import com.example.backend.shipping.application.GeocodingService;
import com.example.backend.shipping.domain.model.valueobject.Address;
import com.example.backend.shipping.domain.model.valueobject.GeoPoint;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.when;

public final class GeocodingStubs {

    public static final String WARSAW = "Warszawa";
    public static final String KRAKOW = "Kraków";
    public static final String BERLIN = "Berlin";

    public static final GeoPoint WARSAW_POINT = new GeoPoint(52.2297, 21.0122);
    public static final GeoPoint KRAKOW_POINT = new GeoPoint(50.0614, 19.9366);
    public static final GeoPoint BERLIN_POINT = new GeoPoint(52.5200, 13.4050);

    private GeocodingStubs() {
    }

    static void stubCities(GeocodingService geocodingService) {
        when(geocodingService.geocode(inCity(WARSAW))).thenReturn(WARSAW_POINT);
        when(geocodingService.geocode(inCity(KRAKOW))).thenReturn(KRAKOW_POINT);
        when(geocodingService.geocode(inCity(BERLIN))).thenReturn(BERLIN_POINT);
    }

    private static Address inCity(String city) {
        return argThat(address -> address != null && address.city().equals(city));
    }
}
