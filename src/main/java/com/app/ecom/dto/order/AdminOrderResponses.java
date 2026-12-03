package com.app.ecom.dto.order;

import com.app.ecom.dto.cart.CartResponse.Pricing;
import com.app.ecom.entity.Order;
import com.app.ecom.entity.User;
import com.app.ecom.enums.FulfillmentStatus;
import com.app.ecom.enums.PaymentMethod;
import com.app.ecom.enums.PaymentStatus;
import com.fasterxml.jackson.annotation.JsonUnwrapped;

import java.time.Instant;

/** Admin views of orders: the customer views plus who placed them. */
public final class AdminOrderResponses {

    private AdminOrderResponses() {
    }

    public record Customer(String id, String name, String email) {
        public static Customer from(User u) {
            return new Customer(String.valueOf(u.getId()), u.getName(), u.getEmail());
        }
    }

    public record Summary(
        String id, Instant createdAt, Pricing pricing, PaymentStatus paymentStatus, FulfillmentStatus fulfillmentStatus,
        int itemCount, String firstItemName, OrderResponse.Line firstItem, Customer customer, PaymentMethod paymentMethod
    ) {
        public static Summary from(Order o) {
            OrderSummaryResponse s = OrderSummaryResponse.from(o);
            return new Summary(s.id(), s.createdAt(), s.pricing(), s.paymentStatus(), s.fulfillmentStatus(), s.itemCount(),
                s.firstItemName(), s.firstItem(), Customer.from(o.getUser()), o.getPaymentMethod());
        }
    }

    public record Detail(@JsonUnwrapped OrderResponse order, Customer customer) {
        public static Detail from(Order o) {
            return new Detail(OrderResponse.from(o), Customer.from(o.getUser()));
        }
    }
}
