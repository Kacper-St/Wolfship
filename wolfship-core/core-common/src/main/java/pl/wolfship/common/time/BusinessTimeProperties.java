package pl.wolfship.common.time;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.LocalTime;
import java.time.ZoneId;

@Validated
@ConfigurationProperties("app.business-time")
public record BusinessTimeProperties(
        @NotNull ZoneId zone,
        @NotNull LocalTime cutoff
) {}
