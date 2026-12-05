package com.app.ecom.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Embeddable
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class ShippingAddress {

    @Column(name = "ship_full_name", nullable = false, length = 80)
    private String fullName;

    @Column(name = "ship_phone", nullable = false, length = 20)
    private String phone;

    @Column(name = "ship_line1", nullable = false, length = 120)
    private String line1;

    @Column(name = "ship_line2", length = 120)
    private String line2;

    @Column(name = "ship_city", nullable = false, length = 60)
    private String city;

    @Column(name = "ship_state", nullable = false, length = 60)
    private String state;

    @Column(name = "ship_pincode", nullable = false, length = 6)
    private String pincode;
}
