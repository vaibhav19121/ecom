package com.app.ecom.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;

/** Payment is tracked separately from fulfilment. Only the payment provider (webhook) marks an order PAID. */
public enum PaymentStatus {
    PENDING, PAID, FAILED, REFUNDED;

    @JsonValue
    public String value() {
        return name().toLowerCase();
    }

    @JsonCreator
    public static PaymentStatus fromValue(String value) {
        return Arrays.stream(values()).filter(s -> s.name().equalsIgnoreCase(value)).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Unknown payment status: " + value));
    }
}
