package com.app.ecom.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;
import java.util.Set;

/**
 * Where an order is in delivery. The allowed moves live here, in one place, and match the
 * storefront's FULFILLMENT_TRANSITIONS. Moving past PLACED also needs a paid order (checked by the service).
 */
public enum FulfillmentStatus {
    PLACED("Order placed"),
    PROCESSING("Processing"),
    READY_FOR_DELIVERY("Ready for delivery"),
    OUT_FOR_DELIVERY("Out for delivery"),
    DELIVERED("Delivered"),
    CANCELLED("Cancelled");

    private final String label;

    FulfillmentStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public Set<FulfillmentStatus> next() {
        return switch (this) {
            case PLACED -> Set.of(PROCESSING, CANCELLED);
            case PROCESSING -> Set.of(READY_FOR_DELIVERY, CANCELLED);
            case READY_FOR_DELIVERY -> Set.of(OUT_FOR_DELIVERY, CANCELLED);
            case OUT_FOR_DELIVERY -> Set.of(DELIVERED);
            case DELIVERED, CANCELLED -> Set.of();
        };
    }

    public boolean canMoveTo(FulfillmentStatus target) {
        return next().contains(target);
    }

    /** Paid orders in these states are the operations backlog. */
    public boolean isOpen() {
        return this != DELIVERED && this != CANCELLED;
    }

    @JsonValue
    public String value() {
        return name().toLowerCase();
    }

    @JsonCreator
    public static FulfillmentStatus fromValue(String value) {
        return Arrays.stream(values()).filter(s -> s.name().equalsIgnoreCase(value)).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Unknown fulfilment status: " + value));
    }
}
