package com.example.backend.shipping.domain.model.valueobject;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;

@Converter(autoApply = true)
public class GeoPointConverter implements AttributeConverter<GeoPoint, Point> {

    private static final int WGS84_SRID = 4326;
    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), WGS84_SRID);

    @Override
    public Point convertToDatabaseColumn(GeoPoint geoPoint) {
        return geoPoint == null ? null : GEOMETRY_FACTORY.createPoint(new Coordinate(geoPoint.longitude(), geoPoint.latitude()));
    }

    @Override
    public GeoPoint convertToEntityAttribute(Point point) {
        return point == null ? null : new GeoPoint(point.getY(), point.getX());
    }
}
