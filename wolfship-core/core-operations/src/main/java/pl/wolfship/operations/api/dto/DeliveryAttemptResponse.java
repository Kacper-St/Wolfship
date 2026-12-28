package pl.wolfship.operations.api.dto;

import pl.wolfship.events.DeliveryFailureReason;

import java.time.LocalDate;

public record DeliveryAttemptResponse(
        int attemptNumber,
        DeliveryFailureReason reason,
        LocalDate nextAttemptDate,
        boolean returnToSender
) {}
