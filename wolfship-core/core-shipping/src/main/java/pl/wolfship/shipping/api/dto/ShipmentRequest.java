package pl.wolfship.shipping.api.dto;

import pl.wolfship.shipping.domain.model.ShipmentSize;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record ShipmentRequest(

        @NotNull(message = "Sender address is required")
        @Valid
        AddressDto senderAddress,

        @NotNull(message = "Receiver address is required")
        @Valid
        AddressDto receiverAddress,

        @NotNull(message = "Size is required")
        ShipmentSize size
) {}
