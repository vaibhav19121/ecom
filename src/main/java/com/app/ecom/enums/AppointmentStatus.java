package com.app.ecom.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;
import java.util.Set;

/** Matches APPOINTMENT_TRANSITIONS in the storefront's service-booking.constants.ts. */
public enum AppointmentStatus {
    BOOKED("Booked"),
    CONFIRMED("Confirmed"),
    IN_PROGRESS("In progress"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled"),
    NO_SHOW("No-show");

    private final String label;

    AppointmentStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Staff-side moves. */
    public Set<AppointmentStatus> next() {
        return switch (this) {
            case BOOKED -> Set.of(CONFIRMED, CANCELLED);
            case CONFIRMED -> Set.of(IN_PROGRESS, NO_SHOW, CANCELLED);
            case IN_PROGRESS -> Set.of(COMPLETED);
            case COMPLETED, CANCELLED, NO_SHOW -> Set.of();
        };
    }

    /** Appointments in these states occupy a bay. */
    public static final Set<AppointmentStatus> BLOCKING = Set.of(BOOKED, CONFIRMED, IN_PROGRESS, COMPLETED);

    @JsonValue
    public String value() {
        return name().toLowerCase();
    }

    @JsonCreator
    public static AppointmentStatus fromValue(String value) {
        return Arrays.stream(values()).filter(s -> s.name().equalsIgnoreCase(value)).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Unknown appointment status: " + value));
    }
}
