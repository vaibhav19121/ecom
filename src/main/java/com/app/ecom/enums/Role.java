package com.app.ecom.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;

/**
 * Account roles. Spring Security sees them as authorities "ROLE_USER", "ROLE_ADMIN", ...
 * <ul>
 *   <li>{@link #USER}          – customer: shops, manages own cart/orders/appointments. Every self-registered account.</li>
 *   <li>{@link #ADMIN}         – back office: everything. Only granted by another admin or the bootstrap admin.</li>
 *   <li>{@link #SERVICE_STAFF} – service centre staff: manages appointments.</li>
 *   <li>{@link #ANALYST}       – read-only access to dashboards and analytics.</li>
 * </ul>
 * The stored value stays "USER" (not "CUSTOMER") so existing rows remain valid; the JSON
 * value is the storefront's name for the role ("customer", "admin", "service_staff", "analyst").
 */
public enum Role {
    USER("customer"),
    ADMIN("admin"),
    SERVICE_STAFF("service_staff"),
    ANALYST("analyst");

    private final String value;

    Role(String value) {
        this.value = value;
    }

    @JsonValue
    public String value() {
        return value;
    }

    /** Accepts the JSON value ("customer") or the enum name ("USER"), case-insensitively. */
    @JsonCreator
    public static Role fromValue(String value) {
        return Arrays.stream(values())
            .filter(r -> r.value.equalsIgnoreCase(value) || r.name().equalsIgnoreCase(value))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Unknown role: " + value));
    }

    public boolean isStaff() {
        return this != USER;
    }
}
