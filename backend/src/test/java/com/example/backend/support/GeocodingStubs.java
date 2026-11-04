package com.example.backend.support;

import com.example.backend.shipping.application.GeocodingService;
import com.example.backend.shipping.domain.model.valueobject.Address;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.when;

public final class GeocodingStubs {

    public static final String WARSAW = "Warszawa";
    public static final String KRAKOW = "Kraków";
    public static final String BERLIN = "Berlin";

    private static final int WGS84_SRID = 4326;
    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), WGS84_SRID);

    public static final Point WARSAW_POINT = GEOMETRY_FACTORY.createPoint(new Coordinate(21.0122, 52.2297));
    public static final Point KRAKOW_POINT = GEOMETRY_FACTORY.createPoint(new Coordinate(19.9366, 50.0614));
    public static final Point BERLIN_POINT = GEOMETRY_FACTORY.createPoint(new Coordinate(13.4050, 52.5200));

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
