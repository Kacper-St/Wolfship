package com.example.backend.common;

import com.example.backend.common.api.SortValidator;
import com.example.backend.common.exception.InvalidSortPropertyException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("SortValidator")
class SortValidatorTest {

    private static final Set<String> ALLOWED = Set.of("createdAt", "status");

    private final SortValidator sortValidator = new SortValidator();

    @Test
    @DisplayName("accepts allowed sort property")
    void acceptsAllowedProperty() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by("createdAt"));

        assertThatCode(() -> sortValidator.validate(pageable, ALLOWED)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("rejects disallowed sort property with its name")
    void rejectsDisallowedProperty() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by("createdAt", "password"));

        assertThatThrownBy(() -> sortValidator.validate(pageable, ALLOWED))
                .isInstanceOf(InvalidSortPropertyException.class)
                .hasMessageContaining("password");
    }

    @Test
    @DisplayName("accepts request without sorting")
    void acceptsUnsortedRequest() {
        Pageable pageable = PageRequest.of(0, 10);

        assertThatCode(() -> sortValidator.validate(pageable, ALLOWED)).doesNotThrowAnyException();
    }
}
