package com.app.ecom.dto.service;

import com.app.ecom.enums.AppointmentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateAppointmentStatusRequest(
    @NotNull(message = "Choose a status.") AppointmentStatus status,
    @Size(max = 300) String note
) {
}
