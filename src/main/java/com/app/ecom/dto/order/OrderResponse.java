package com.app.ecom.dto.order;

import com.app.ecom.dto.cart.CartResponse.Pricing;
import com.app.ecom.entity.Order;
import com.app.ecom.entity.OrderLine;
import com.app.ecom.entity.ShippingAddress;
import com.app.ecom.enums.FulfillmentStatus;
import com.app.ecom.enums.PaymentMethod;
import com.app.ecom.enums.PaymentStatus;
import com.app.ecom.enums.ProductCategory;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** An order as its customer sees it. */
public record OrderResponse(
    String id,
    Instant createdAt,
    List<Line> items,
    Pricing pricing,
    String promoCode,
    Address shippingAddress,
    PaymentMethod paymentMethod,
    PaymentStatus paymentStatus,
    FulfillmentStatus fulfillmentStatus,
    List<Event> history,
    String paymentSessionId
) {

    public record Line(
        String id, String productId, String sku, String productName, String brand, ProductCategory category,
        String icon, String tint, String imageUrl, int quantity, BigDecimal unitPrice, BigDecimal lineTotal
    ) {
        public static Line from(OrderLine l) {
            return new Line(String.valueOf(l.getId()), l.getProduct().getId(), l.getSku(), l.getProductName(), l.getBrand(),
                l.getCategory(), l.getIcon(), l.getTint(), l.getImageUrl(), l.getQuantity(), l.getUnitPrice(), l.getLineTotal());
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Address(String fullName, String phone, String line1, String line2, String city, String state, String pincode) {
        public static Address from(ShippingAddress a) {
            return new Address(a.getFullName(), a.getPhone(), a.getLine1(), a.getLine2(), a.getCity(), a.getState(), a.getPincode());
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Event(String type, String status, Instant at, String note) {
    }

    public static Pricing pricing(Order o) {
        return new Pricing(o.getCurrency(), o.getSubtotal(), o.getDiscount(), o.getTax(), o.getTaxRatePercent(),
            o.getShipping(), o.getTotal());
    }

    public static OrderResponse from(Order o) {
        return new OrderResponse(
            o.getId(),
            o.getCreatedAt(),
            o.getLines().stream().map(Line::from).toList(),
            pricing(o),
            o.getPromoCode(),
            Address.from(o.getShippingAddress()),
            o.getPaymentMethod(),
            o.getPaymentStatus(),
            o.getFulfillmentStatus(),
            o.getHistory().stream().map(e -> new Event(e.getType(), e.getStatus(), e.getAt(), e.getNote())).toList(),
            o.getPaymentSessionId()
        );
    }
}
