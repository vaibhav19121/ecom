package com.app.ecom.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;

/** Product categories. The JSON/query-string value is the kebab-case slug, e.g. "charging-stations". */
public enum ProductCategory {
    ACCESSORIES("accessories"),
    BATTERIES("batteries"),
    CHARGERS("chargers"),
    CHARGING_STATIONS("charging-stations"),
    SPARE_PARTS("spare-parts");

    private final String value;

    ProductCategory(String value) {
        this.value = value;
    }

    @JsonValue
    public String value() {
        return value;
    }

    /** Accent colour for product illustrations; matches catalog.constants.ts. */
    public String tint() {
        return switch (this) {
            case ACCESSORIES -> "#13867a";
            case BATTERIES -> "#1f5fa8";
            case CHARGERS -> "#b8860b";
            case CHARGING_STATIONS -> "#3f6f8a";
            case SPARE_PARTS -> "#4b5057";
        };
    }

    @JsonCreator
    public static ProductCategory fromValue(String value) {
        return Arrays.stream(values())
            .filter(c -> c.value.equalsIgnoreCase(value))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Unknown category: " + value));
    }
}
