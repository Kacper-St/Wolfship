package com.example.backend.shipping;

import com.example.backend.shipping.domain.exception.InvalidTrackingNumberException;
import com.example.backend.shipping.domain.model.valueobject.TrackingNumber;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("TrackingNumber")
class TrackingNumberTest {

    private static final String VALID_NUMBER = "WLF-20261101-ABCD1234";

    @Test
    @DisplayName("accepts valid number and prints it unchanged")
    void acceptsValidNumber() {
        TrackingNumber trackingNumber = new TrackingNumber(VALID_NUMBER);

        assertThat(trackingNumber.value()).isEqualTo(VALID_NUMBER);
        assertThat(trackingNumber).hasToString(VALID_NUMBER);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "abc",
            "PKG-20261101-ABCD1234",
            "wlf-20261101-abcd1234",
            "WLF-20261101-abcd1234",
            "WLF-20261101-ABCD123",
            "WLF-20261101-ABCD12345",
            "WLF-20261101-ABCD123G",
            "WLF-2026110-ABCD1234",
            " WLF-20261101-ABCD1234",
            "WLF-20261101-ABCD1234\n"
    })
    @DisplayName("rejects number in wrong format")
    void rejectsInvalidNumber(String value) {
        assertThatThrownBy(() -> new TrackingNumber(value))
                .isInstanceOf(InvalidTrackingNumberException.class);
    }
}
