package com.app.ecom.entity;

import com.app.ecom.enums.FulfillmentStatus;
import com.app.ecom.enums.PaymentMethod;
import com.app.ecom.enums.PaymentStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * A placed order. Lines and prices are snapshots taken at checkout, so later catalogue
 * changes don't alter it. Payment status and fulfilment status are separate.
 */
@Entity
@Table(
    name = "orders",
    indexes = {
        @Index(name = "idx_orders_user_created", columnList = "user_id, createdAt"),
        @Index(name = "idx_orders_created", columnList = "createdAt")
    }
)
@Getter
@Setter
@NoArgsConstructor
public class Order {

    /** Human-readable, e.g. "ORD-482913". */
    @Id
    @Column(length = 20)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal discount;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal tax;

    @Column(nullable = false)
    private int taxRatePercent;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal shipping;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total;

    @Column(length = 40)
    private String promoCode;

    @Embedded
    private ShippingAddress shippingAddress;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentMethod paymentMethod;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus paymentStatus = PaymentStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private FulfillmentStatus fulfillmentStatus = FulfillmentStatus.PLACED;

    /** Current payment attempt while payment is pending; null once paid. */
    @Column(unique = true, length = 40)
    private String paymentSessionId;

    /** "userId:Idempotency-Key", so a double-submitted checkout creates one order. */
    @Column(unique = true, length = 120)
    private String idempotencyKey;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<OrderLine> lines = new ArrayList<>();

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("at ASC, id ASC")
    private List<OrderEvent> history = new ArrayList<>();

    public void addEvent(String type, String status, Instant at, String note) {
        history.add(new OrderEvent(this, type, status, at, note));
    }
}
