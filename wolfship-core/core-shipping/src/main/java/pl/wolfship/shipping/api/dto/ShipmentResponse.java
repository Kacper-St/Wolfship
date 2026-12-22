package pl.wolfship.shipping.api.dto;

import pl.wolfship.shipping.domain.model.ServiceLevel;
import pl.wolfship.shipping.domain.model.ShipmentSize;
import pl.wolfship.shipping.domain.model.ShipmentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record ShipmentResponse(
        UUID id,
        String trackingNumber,
        UUID senderId,
        AddressDto senderAddress,
        AddressDto receiverAddress,
        ShipmentStatus status,
        ShipmentSize size,
        Integer weightGrams,
        ServiceLevel serviceLevel,
        BigDecimal declaredValue,
        BigDecimal price,
        String currency,
        LocalDate promisedDeliveryDate,
        String labelDownloadUrl,
        Instant createdAt,
        Instant updatedAt,
        Instant pickedUpAt,
        Instant deliveredAt,
        Instant cancelledAt
) {}
