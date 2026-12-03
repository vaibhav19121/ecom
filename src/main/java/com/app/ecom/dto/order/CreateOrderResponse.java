package com.app.ecom.dto.order;

public record CreateOrderResponse(OrderResponse order, PaymentSessionResponse payment) {
}
