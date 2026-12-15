package pl.wolfship.notification.application;

import pl.wolfship.notification.domain.model.Audience;
import pl.wolfship.notification.domain.model.NotificationType;

import java.util.Map;
import java.util.UUID;

public record NotificationCommand(
        UUID eventId,
        NotificationType type,
        Audience audience,
        String recipient,
        Map<String, Object> model
) {}
