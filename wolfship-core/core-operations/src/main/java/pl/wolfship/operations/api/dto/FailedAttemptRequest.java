package pl.wolfship.operations.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import pl.wolfship.events.DeliveryFailureReason;

public record FailedAttemptRequest(
        @NotNull DeliveryFailureReason reason,
        @Size(max = 500) String note
) {}
