package pl.wolfship.events;

import java.util.UUID;

/**
 * Stop of a courier on the way of one shipment.
 *
 * @param courierUserId identifier of the courier's user account in the identity provider
 * @param address       address the courier has to visit
 */
public record CourierStop(
        UUID courierUserId,
        StopAddress address
) {}
