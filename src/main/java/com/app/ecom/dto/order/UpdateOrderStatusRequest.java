package com.app.ecom.dto.order;

import com.app.ecom.enums.FulfillmentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateOrderStatusRequest(
    @NotNull(message = "Choose a status.") FulfillmentStatus status,
    @Size(max = 300) String note
) {
}
