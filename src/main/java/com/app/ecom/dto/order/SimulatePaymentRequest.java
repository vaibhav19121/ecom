package com.app.ecom.dto.order;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record SimulatePaymentRequest(
    @NotNull @Pattern(regexp = "success|failure", message = "Outcome must be success or failure.") String outcome
) {
}
