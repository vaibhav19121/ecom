package com.app.ecom.dto.service;

import jakarta.validation.constraints.NotNull;

import java.time.Instant;

public record RescheduleRequest(@NotNull(message = "Choose a time.") Instant start) {
}
