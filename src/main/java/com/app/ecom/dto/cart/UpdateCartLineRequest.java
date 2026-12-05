package com.app.ecom.dto.cart;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record UpdateCartLineRequest(
    @NotNull(message = "Quantity must be between 1 and 10.")
    @Min(value = 1, message = "Quantity must be between 1 and 10.")
    @Max(value = 10, message = "Quantity must be between 1 and 10.")
    Integer quantity
) {
}
