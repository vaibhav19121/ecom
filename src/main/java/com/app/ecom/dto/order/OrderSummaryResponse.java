package com.app.ecom.dto.order;

import com.app.ecom.dto.cart.CartResponse.Pricing;
import com.app.ecom.entity.Order;
import com.app.ecom.enums.FulfillmentStatus;
import com.app.ecom.enums.PaymentStatus;

import java.time.Instant;

/** A row of "My orders". */
public record OrderSummaryResponse(
    String id,
    Instant createdAt,
    Pricing pricing,
    PaymentStatus paymentStatus,
    FulfillmentStatus fulfillmentStatus,
    int itemCount,
    String firstItemName,
    OrderResponse.Line firstItem
) {

    public static OrderSummaryResponse from(Order o) {
        OrderResponse.Line first = OrderResponse.Line.from(o.getLines().get(0));
        return new OrderSummaryResponse(
            o.getId(), o.getCreatedAt(), OrderResponse.pricing(o), o.getPaymentStatus(), o.getFulfillmentStatus(),
            o.getLines().stream().mapToInt(l -> l.getQuantity()).sum(), first.productName(), first
        );
    }
}
