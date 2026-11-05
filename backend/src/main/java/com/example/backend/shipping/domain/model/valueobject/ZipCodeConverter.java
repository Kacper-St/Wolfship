package com.example.backend.shipping.domain.model.valueobject;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class ZipCodeConverter implements AttributeConverter<ZipCode, String> {

    @Override
    public String convertToDatabaseColumn(ZipCode zipCode) {
        return zipCode == null ? null : zipCode.value();
    }

    @Override
    public ZipCode convertToEntityAttribute(String value) {
        return value == null ? null : new ZipCode(value);
    }
}
