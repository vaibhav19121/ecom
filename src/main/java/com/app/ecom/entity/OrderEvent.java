package com.app.ecom.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/** One step of an order's status history (payment or fulfilment). */
@Entity
@Table(name = "order_events")
@Getter
@NoArgsConstructor
public class OrderEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    /** "payment" or "fulfillment". */
    @Column(nullable = false, length = 20)
    private String type;

    /** The status's JSON value, e.g. "paid", "out_for_delivery". */
    @Column(nullable = false, length = 30)
    private String status;

    @Column(nullable = false)
    private Instant at;

    @Column(length = 300)
    private String note;

    public OrderEvent(Order order, String type, String status, Instant at, String note) {
        this.order = order;
        this.type = type;
        this.status = status;
        this.at = at;
        this.note = note;
    }
}
