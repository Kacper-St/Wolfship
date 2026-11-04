package com.example.backend.shipping.application;

import com.example.backend.shipping.domain.model.valueobject.Address;
import org.locationtech.jts.geom.Point;

public interface GeocodingService {
    Point geocode(Address address);
}