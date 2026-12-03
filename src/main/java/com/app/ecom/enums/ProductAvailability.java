package com.app.ecom.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;

/** Stock state shown on product cards. JSON value is snake_case, e.g. "in_stock". */
public enum ProductAvailability {
    IN_STOCK,
    OUT_OF_STOCK,
    PRE_ORDER;

    @JsonValue
    public String value() {
        return name().toLowerCase();
    }

    @JsonCreator
    public static ProductAvailability fromValue(String value) {
        return Arrays.stream(values())
            .filter(a -> a.name().equalsIgnoreCase(value))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Unknown availability: " + value));
    }
}
