package pl.wolfship.publication;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties("app.event-publications")
public record EventPublicationProperties(
        @NotNull Duration resubmitInterval,
        @NotNull Duration minAge,
        @Positive int batchSize,
        @Positive int maxAttempts
) {}
