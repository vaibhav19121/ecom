package com.app.ecom.entity;

import com.app.ecom.enums.AppointmentStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
    name = "appointments",
    indexes = {
        @Index(name = "idx_appointments_center_start", columnList = "center_id, startAt"),
        @Index(name = "idx_appointments_user", columnList = "user_id, startAt")
    }
)
@Getter
@Setter
@NoArgsConstructor
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Shown to customers, e.g. "SRV-20431". */
    @Column(nullable = false, unique = true, length = 20)
    private String reference;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "center_id", nullable = false)
    private ServiceCenter center;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "service_type_id", nullable = false)
    private ServiceType serviceType;

    @Column(nullable = false)
    private Instant startAt;

    @Column(nullable = false)
    private Instant endAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AppointmentStatus status = AppointmentStatus.BOOKED;

    @Column(nullable = false, length = 60)
    private String vehicleLabel;

    @Column(length = 20)
    private String vehicleRegistration;

    /** "car" or "two_wheeler". */
    @Column(nullable = false, length = 20)
    private String vehicleClass;

    @Column(nullable = false, length = 20)
    private String contactPhone;

    @Column(length = 300)
    private String notes;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(unique = true, length = 120)
    private String idempotencyKey;

    @OneToMany(mappedBy = "appointment", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("at ASC, id ASC")
    private List<AppointmentEvent> history = new ArrayList<>();

    public void addEvent(AppointmentStatus status, Instant at, String note) {
        history.add(new AppointmentEvent(this, status, at, note));
    }
}
