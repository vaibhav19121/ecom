package com.app.ecom.dto.service;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/** Same rules as the storefront's appointment.schema.ts. */
public record CreateAppointmentRequest(
    @NotBlank(message = "Choose a service.") String serviceTypeId,
    @NotBlank(message = "Choose a service centre.") String centerId,
    @NotNull(message = "Choose a time.") Instant start,
    @NotNull(message = "Tell us which vehicle to service.") @Valid Vehicle vehicle,
    @NotBlank(message = "Enter a valid Indian mobile number.")
    @Pattern(regexp = "^\\s*(\\+91[\\s-]?)?[6-9]\\d{4}[\\s-]?\\d{5}\\s*$", message = "Enter a valid Indian mobile number.")
    String contactPhone,
    @Size(max = 300, message = "Keep notes under 300 characters.") String notes
) {

    public record Vehicle(
        @NotBlank(message = "Enter the make and model.") @Size(min = 2, max = 60, message = "Enter the make and model.")
        String label,
        @NotBlank(message = "Enter the registration number.")
        @Pattern(regexp = "^\\s*[A-Za-z]{2}[\\s-]?\\d{1,2}[\\s-]?[A-Za-z]{0,3}[\\s-]?\\d{1,4}\\s*$",
            message = "Use a registration like MH 12 AB 1234.")
        String registration,
        @NotNull(message = "Choose a vehicle type.") @Pattern(regexp = "car|two_wheeler", message = "Choose a vehicle type.")
        String vehicleClass
    ) {
    }
}
