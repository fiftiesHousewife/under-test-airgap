package io.github.fiftieshousewife.airgap.localstart.explore.guards.fixture;

import jakarta.persistence.AttributeConverter;

// A true-or-false field kept in a column as Y or N, as many older schemas keep a flag
public class YesNo implements AttributeConverter<Boolean, String> {

    @Override
    public String convertToDatabaseColumn(final Boolean value) {
        return Boolean.TRUE.equals(value) ? "Y" : "N";
    }

    @Override
    public Boolean convertToEntityAttribute(final String column) {
        return "Y".equals(column);
    }
}
