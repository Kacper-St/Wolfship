package com.example.backend.support;

import com.example.backend.shipping.application.GeocodingService;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

public final class GeocodingStubs {

    public static final String WARSAW = "Warszawa";
    public static final String KRAKOW = "Kraków";

    private static final int WGS84_SRID = 4326;
    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), WGS84_SRID);

    public static final Point WARSAW_POINT = GEOMETRY_FACTORY.createPoint(new Coordinate(21.0122, 52.2297));
    public static final Point KRAKOW_POINT = GEOMETRY_FACTORY.createPoint(new Coordinate(19.9366, 50.0614));

    private GeocodingStubs() {
    }

    static void stubCities(GeocodingService geocodingService) {
        when(geocodingService.geocode(any(), any(), eq(WARSAW), any(), any())).thenReturn(WARSAW_POINT);
        when(geocodingService.geocode(any(), any(), eq(KRAKOW), any(), any())).thenReturn(KRAKOW_POINT);
    }
}
