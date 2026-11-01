package com.example.backend.shipping;

import com.example.backend.shipping.domain.model.valueobject.TrackingNumber;
import com.example.backend.shipping.domain.model.valueobject.TrackingNumberConverter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("TrackingNumberConverter")
class TrackingNumberConverterTest {

    private static final String VALUE = "WLF-20261101-ABCD1234";

    private final TrackingNumberConverter converter = new TrackingNumberConverter();

    @Test
    @DisplayName("stores number as plain text")
    void convertsToColumn() {
        assertThat(converter.convertToDatabaseColumn(new TrackingNumber(VALUE))).isEqualTo(VALUE);
    }

    @Test
    @DisplayName("restores number from plain text")
    void convertsToAttribute() {
        assertThat(converter.convertToEntityAttribute(VALUE)).isEqualTo(new TrackingNumber(VALUE));
    }

    @Test
    @DisplayName("keeps null in both directions")
    void keepsNull() {
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
        assertThat(converter.convertToEntityAttribute(null)).isNull();
    }
}
