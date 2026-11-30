package com.app.ecom.enums;

import com.fasterxml.jackson.annotation.JsonValue;

/** Stock state shown on product cards. JSON value is snake_case, e.g. "in_stock". */
public enum ProductAvailability {
    IN_STOCK,
    OUT_OF_STOCK,
    PRE_ORDER;

    @JsonValue
    public String value() {
        return name().toLowerCase();
    }
}
