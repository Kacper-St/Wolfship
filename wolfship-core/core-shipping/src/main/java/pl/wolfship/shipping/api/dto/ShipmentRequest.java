package pl.wolfship.shipping.api.dto;

import pl.wolfship.shipping.domain.model.ServiceLevel;
import pl.wolfship.shipping.domain.model.ShipmentSize;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record ShipmentRequest(

        @NotNull(message = "Sender address is required")
        @Valid
        AddressDto senderAddress,

        @NotNull(message = "Receiver address is required")
        @Valid
        AddressDto receiverAddress,

        @NotNull(message = "Size is required")
        ShipmentSize size,

        @NotNull(message = "Weight is required")
        @Positive
        @Max(30_000)
        Integer weightGrams,

        @NotNull(message = "Service level is required")
        ServiceLevel serviceLevel,

        @DecimalMin("0.01")
        @Digits(integer = 7, fraction = 2)
        BigDecimal declaredValue
) {}
