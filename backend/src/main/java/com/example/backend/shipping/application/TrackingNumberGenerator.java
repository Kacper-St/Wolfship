package com.example.backend.shipping.application;

import com.example.backend.shipping.domain.model.valueobject.TrackingNumber;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class TrackingNumberGenerator {

    private final Clock clock;

    public TrackingNumber generate() {
        String date = LocalDate.now(clock)
                .format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String unique = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 8)
                .toUpperCase();
        return new TrackingNumber(TrackingNumber.PREFIX + date + "-" + unique);
    }
}
