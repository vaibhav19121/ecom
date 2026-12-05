package com.app.ecom.entity;

import com.app.ecom.enums.AppointmentStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "appointment_events")
@Getter
@NoArgsConstructor
public class AppointmentEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "appointment_id", nullable = false)
    private Appointment appointment;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AppointmentStatus status;

    @Column(nullable = false)
    private Instant at;

    @Column(length = 300)
    private String note;

    public AppointmentEvent(Appointment appointment, AppointmentStatus status, Instant at, String note) {
        this.appointment = appointment;
        this.status = status;
        this.at = at;
        this.note = note;
    }
}
