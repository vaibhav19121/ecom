package com.app.ecom.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One row of a product's specification table, e.g. "Weight" → "1.35 kg". */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProductSpec {

    @Column(nullable = false, length = 100)
    private String label;

    @Column(nullable = false, length = 255)
    private String value;
}
