package com.app.ecom.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalTime;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "service_centers")
@Getter
@Setter
@NoArgsConstructor
public class ServiceCenter {

    @Id
    @Column(length = 40)
    private String id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 200)
    private String address;

    @Column(nullable = false, length = 60)
    private String city;

    @Column(nullable = false, length = 30)
    private String phone;

    /** Wall-clock store time (IST). */
    @Column(nullable = false)
    private LocalTime opensAt;

    @Column(nullable = false)
    private LocalTime closesAt;

    /** 0 = Sunday … 6 = Saturday. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "service_center_closed_days", joinColumns = @JoinColumn(name = "center_id"))
    @Column(name = "weekday", nullable = false)
    private Set<Integer> closedWeekdays = new LinkedHashSet<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "service_center_types", joinColumns = @JoinColumn(name = "center_id"))
    @Column(name = "service_type_id", nullable = false, length = 40)
    @OrderColumn(name = "position")
    private java.util.List<String> serviceTypeIds = new java.util.ArrayList<>();

    /** Appointments that can run at the same time. Internal; not exposed. */
    @Column(nullable = false)
    private int bays;

    @Column(nullable = false)
    private int position;
}
