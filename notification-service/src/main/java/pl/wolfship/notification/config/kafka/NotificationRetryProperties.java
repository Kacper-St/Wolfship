package pl.wolfship.notification.config.kafka;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties("app.notifications.retry")
public record NotificationRetryProperties(
        @NotNull Duration initialInterval,
        @Positive double multiplier,
        @NotNull Duration maxInterval,
        @NotNull Duration maxElapsedTime
) {}
