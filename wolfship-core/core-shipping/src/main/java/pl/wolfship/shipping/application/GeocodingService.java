package pl.wolfship.shipping.application;

import pl.wolfship.shipping.domain.model.valueobject.Address;
import pl.wolfship.shipping.domain.model.valueobject.GeoPoint;

public interface GeocodingService {
    GeoPoint geocode(Address address);
}