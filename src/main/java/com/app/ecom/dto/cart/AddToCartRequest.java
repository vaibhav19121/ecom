package com.app.ecom.dto.cart;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record AddToCartRequest(
    @NotBlank(message = "Choose a product.") String productId,
    @Min(value = 1, message = "Quantity must be at least 1.") @Max(value = 10, message = "You can order up to 10 of this item.")
    Integer quantity
) {
}
