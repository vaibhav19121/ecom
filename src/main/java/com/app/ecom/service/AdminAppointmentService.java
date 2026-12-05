package com.app.ecom.service;

import com.app.ecom.common.exception.ConflictException;
import com.app.ecom.common.exception.ResourceNotFoundException;
import com.app.ecom.common.response.Paginated;
import com.app.ecom.config.StoreClock;
import com.app.ecom.dto.order.AdminOrderResponses;
import com.app.ecom.dto.service.ServiceResponses.AdminAppointmentView;
import com.app.ecom.entity.Appointment;
import com.app.ecom.entity.User;
import com.app.ecom.enums.AppointmentStatus;
import com.app.ecom.repository.AppointmentRepository;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Appointment management for admins and service staff. */
@Service
@RequiredArgsConstructor
public class AdminAppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final ServiceBookingService bookingService;
    private final AuditService auditService;

    public record Filters(String q, String centerId, AppointmentStatus status, LocalDate from, LocalDate to,
                          String sort, int page, int pageSize) {
    }

    @Transactional(readOnly = true)
    public Paginated<AdminAppointmentView> list(Filters f) {
        String[] parts = f.sort() == null ? new String[0] : f.sort().split(":");
        String field = parts.length > 0 && parts[0].equals("createdAt") ? "createdAt" : "startAt";
        boolean desc = parts.length > 1 && parts[1].equals("desc");
        Sort sort = Sort.by(desc ? Sort.Direction.DESC : Sort.Direction.ASC, field).and(Sort.by("id"));
        int size = Math.min(100, Math.max(1, f.pageSize()));
        var page = appointmentRepository.findAll(matching(f), PageRequest.of(Math.max(1, f.page()) - 1, size, sort));
        return Paginated.from(page, this::toAdmin);
    }

    @Transactional
    public AdminAppointmentView updateStatus(Long id, AppointmentStatus target, String note, User actor) {
        Appointment a = appointmentRepository.findByIdForUpdate(id).orElseThrow(() -> new ResourceNotFoundException("Appointment not found."));
        AppointmentStatus current = a.getStatus();
        if (!current.next().contains(target)) {
            throw new ConflictException("Can’t change “" + current.label() + "” to “" + target.label() + "”.", "invalid_transition");
        }
        if ((target == AppointmentStatus.IN_PROGRESS || target == AppointmentStatus.NO_SHOW)
            && Duration.between(Instant.now(), a.getStartAt()).compareTo(Duration.ofHours(1)) > 0) {
            throw new ConflictException("This can only be set from one hour before the appointment.", "too_early");
        }
        a.setStatus(target);
        a.addEvent(target, Instant.now(), note == null || note.isBlank() ? null : note.trim());
        auditService.record(actor, "appointment.status", "appointment", a.getId(),
            a.getReference() + ": " + current.label() + " → " + target.label());
        return toAdmin(a);
    }

    private AdminAppointmentView toAdmin(Appointment a) {
        return new AdminAppointmentView(bookingService.view(a), AdminOrderResponses.Customer.from(a.getUser()));
    }

    private static Specification<Appointment> matching(Filters f) {
        return (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (f.q() != null && !f.q().isBlank()) {
                Join<Appointment, User> user = root.join("user");
                String like = "%" + f.q().trim().toLowerCase(Locale.ROOT) + "%";
                p.add(cb.or(
                    cb.like(cb.lower(root.get("reference")), like),
                    cb.like(cb.lower(user.get("name")), like),
                    cb.like(cb.lower(root.get("vehicleLabel")), like),
                    cb.like(cb.lower(cb.coalesce(root.get("vehicleRegistration"), "")), like)
                ));
            }
            if (f.centerId() != null && !f.centerId().isBlank()) {
                p.add(cb.equal(root.get("center").get("id"), f.centerId()));
            }
            if (f.status() != null) {
                p.add(cb.equal(root.get("status"), f.status()));
            }
            if (f.from() != null) {
                p.add(cb.greaterThanOrEqualTo(root.get("startAt"), f.from().atStartOfDay(StoreClock.ZONE).toInstant()));
            }
            if (f.to() != null) {
                p.add(cb.lessThan(root.get("startAt"), f.to().plusDays(1).atStartOfDay(StoreClock.ZONE).toInstant()));
            }
            return cb.and(p.toArray(Predicate[]::new));
        };
    }
}
