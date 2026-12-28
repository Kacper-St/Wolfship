package pl.wolfship.operations.application;

import pl.wolfship.operations.domain.model.Courier;

import java.util.UUID;

/**
 * Connection between two consecutive hubs of a route with the courier chosen for it.
 *
 * @param sourceHubId hub where the connection starts
 * @param targetHubId hub where the connection ends
 * @param courier     courier serving the connection, {@code null} when none is available
 */
public record LineHaulLeg(
        UUID sourceHubId,
        UUID targetHubId,
        Courier courier
) {}
