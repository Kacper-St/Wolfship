package pl.wolfship.shipping.api.dto;

import pl.wolfship.events.StopAddress;

public record CourierStopResponse(
        String trackingNumber,
        StopAddress stopAddress,
        String fullName,
        String phoneNumber,
        String streetLine,
        String cityLine
) {}
