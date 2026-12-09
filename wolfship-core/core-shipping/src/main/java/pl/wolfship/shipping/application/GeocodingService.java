package pl.wolfship.shipping.application;

import pl.wolfship.shipping.domain.model.valueobject.Address;
import pl.wolfship.shipping.domain.model.valueobject.GeoPoint;

/**
 * Translates postal addresses into geographic coordinates used for zone resolution and routing.
 */
public interface GeocodingService {
    /**
     * Finds the coordinates of an address.
     *
     * @param address postal address to locate
     * @return coordinates of the best match
     * @throws pl.wolfship.shipping.domain.exception.InvalidAddressException if the address cannot be found
     * @throws pl.wolfship.shipping.domain.exception.GeocodingException if the geocoding provider is unavailable
     */
    GeoPoint geocode(Address address);
}