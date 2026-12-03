package com.app.ecom.dto.service;

import com.app.ecom.dto.order.AdminOrderResponses;
import com.app.ecom.entity.Appointment;
import com.app.ecom.entity.ServiceCenter;
import com.app.ecom.entity.ServiceType;
import com.app.ecom.enums.AppointmentStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonUnwrapped;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Response shapes for service booking, matching the storefront's appointment.types.ts. */
public final class ServiceResponses {

    private ServiceResponses() {
    }

    private static final DateTimeFormatter HHMM = DateTimeFormatter.ofPattern("HH:mm");

    public record Type(String id, String name, String description, int durationMinutes, BigDecimal priceFrom,
                       String currency, String appliesTo) {
        public static Type from(ServiceType t) {
            return new Type(t.getId(), t.getName(), t.getDescription(), t.getDurationMinutes(), t.getPriceFrom(),
                t.getCurrency(), t.getAppliesTo());
        }
    }

    public record Center(String id, String name, String address, String city, String phone, String opensAt,
                         String closesAt, List<Integer> closedWeekdays, List<String> serviceTypeIds) {
        public static Center from(ServiceCenter c) {
            return new Center(c.getId(), c.getName(), c.getAddress(), c.getCity(), c.getPhone(), c.getOpensAt().format(HHMM),
                c.getClosesAt().format(HHMM), c.getClosedWeekdays().stream().sorted().toList(), List.copyOf(c.getServiceTypeIds()));
        }
    }

    public record Slot(Instant start, Instant end, boolean available) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Slots(String centerId, String serviceTypeId, LocalDate date, List<Slot> slots, String closedReason) {
    }

    public record TypeRef(String id, String name, int durationMinutes, BigDecimal priceFrom, String currency) {
    }

    public record CenterRef(String id, String name, String address, String city, String phone) {
    }

    public record Vehicle(String label, String registration, String vehicleClass) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Event(AppointmentStatus status, Instant at, String note) {
    }

    public record AppointmentView(
        String id, String reference, AppointmentStatus status, Instant start, Instant end, TypeRef serviceType,
        CenterRef center, Vehicle vehicle, String contactPhone, String notes, Instant createdAt, List<Event> history,
        boolean canChange
    ) {
        public static AppointmentView from(Appointment a, boolean canChange) {
            ServiceType t = a.getServiceType();
            ServiceCenter c = a.getCenter();
            return new AppointmentView(
                String.valueOf(a.getId()), a.getReference(), a.getStatus(), a.getStartAt(), a.getEndAt(),
                new TypeRef(t.getId(), t.getName(), t.getDurationMinutes(), t.getPriceFrom(), t.getCurrency()),
                new CenterRef(c.getId(), c.getName(), c.getAddress(), c.getCity(), c.getPhone()),
                new Vehicle(a.getVehicleLabel(), a.getVehicleRegistration(), a.getVehicleClass()),
                a.getContactPhone(), a.getNotes(), a.getCreatedAt(),
                a.getHistory().stream().map(e -> new Event(e.getStatus(), e.getAt(), e.getNote())).toList(),
                canChange
            );
        }
    }

    public record AdminAppointmentView(@JsonUnwrapped AppointmentView appointment, AdminOrderResponses.Customer customer) {
    }
}
