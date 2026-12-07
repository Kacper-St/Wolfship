package com.example.backend.shipping.application;

import com.example.backend.shipping.domain.model.valueobject.Address;
import com.example.backend.shipping.domain.model.valueobject.GeoPoint;

public interface GeocodingService {
    GeoPoint geocode(Address address);
}