package pl.wolfship.operations.application;

import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.delivery-code")
public record DeliveryCodeProperties(@Positive int maxIssuesPerDay) {}
