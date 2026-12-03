package com.app.ecom.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "service_types")
@Getter
@Setter
@NoArgsConstructor
public class ServiceType {

    @Id
    @Column(length = 40)
    private String id;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(nullable = false, length = 300)
    private String description;

    @Column(nullable = false)
    private int durationMinutes;

    /** Indicative starting price; the centre confirms the final amount. */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal priceFrom;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    /** "all", "car" or "two_wheeler". */
    @Column(nullable = false, length = 20)
    private String appliesTo = "all";

    @Column(nullable = false)
    private int position;
}
