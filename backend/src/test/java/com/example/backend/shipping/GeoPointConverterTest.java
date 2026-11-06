package com.example.backend.shipping;

import com.example.backend.shipping.domain.model.valueobject.GeoPointConverter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Point;

import static com.example.backend.support.GeocodingStubs.WARSAW_POINT;
import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("GeoPointConverter")
class GeoPointConverterTest {

    private static final int WGS84_SRID = 4326;

    private final GeoPointConverter converter = new GeoPointConverter();

    @Test
    @DisplayName("stores longitude as x and latitude as y in WGS84 and reads them back")
    void mapsAxesBothWays() {
        Point point = converter.convertToDatabaseColumn(WARSAW_POINT);

        assertThat(point.getX()).isEqualTo(WARSAW_POINT.longitude());
        assertThat(point.getY()).isEqualTo(WARSAW_POINT.latitude());
        assertThat(point.getSRID()).isEqualTo(WGS84_SRID);
        assertThat(converter.convertToEntityAttribute(point)).isEqualTo(WARSAW_POINT);
    }
}
