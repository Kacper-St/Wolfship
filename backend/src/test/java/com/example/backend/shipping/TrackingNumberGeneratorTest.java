package com.example.backend.shipping;

import com.example.backend.shipping.application.TrackingNumberGenerator;
import com.example.backend.shipping.domain.model.valueobject.TrackingNumber;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("TrackingNumberGenerator")
class TrackingNumberGeneratorTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-09-24T18:00:00Z"), ZoneOffset.UTC);

    private final TrackingNumberGenerator generator = new TrackingNumberGenerator(clock);

    @Test
    @DisplayName("generates number with clock date and 8 uppercase hex characters")
    void generatesNumberWithClockDate() {
        TrackingNumber trackingNumber = generator.generate();

        assertThat(trackingNumber.value()).matches("WLF-20260924-[0-9A-F]{8}");
    }
}
