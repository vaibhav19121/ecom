package com.app.ecom.service;

import com.app.ecom.common.exception.ConflictException;
import com.app.ecom.common.exception.ResourceNotFoundException;
import com.app.ecom.config.StoreClock;
import com.app.ecom.dto.service.CreateAppointmentRequest;
import com.app.ecom.dto.service.ServiceResponses.*;
import com.app.ecom.entity.Appointment;
import com.app.ecom.entity.ServiceCenter;
import com.app.ecom.entity.ServiceType;
import com.app.ecom.entity.User;
import com.app.ecom.enums.AppointmentStatus;
import com.app.ecom.repository.AppointmentRepository;
import com.app.ecom.repository.ServiceCenterRepository;
import com.app.ecom.repository.ServiceTypeRepository;
import com.app.ecom.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Service appointments. Availability is computed from opening hours, bays and existing
 * bookings. Booking and rescheduling take a row lock on the centre, re-check the slot,
 * then write, so two people can never take the last bay at the same time.
 */
@Service
@RequiredArgsConstructor
public class ServiceBookingService {

    public static final int SLOT_MINUTES = 30;
    public static final Duration LEAD_TIME = Duration.ofHours(2);
    public static final int BOOKING_WINDOW_DAYS = 30;
    public static final Duration CHANGE_CUTOFF = Duration.ofHours(24);
    public static final int MAX_UPCOMING_PER_CUSTOMER = 3;
    private static final Set<AppointmentStatus> UPCOMING = Set.of(AppointmentStatus.BOOKED, AppointmentStatus.CONFIRMED);
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final ServiceTypeRepository typeRepository;
    private final ServiceCenterRepository centerRepository;
    private final AppointmentRepository appointmentRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<Type> types() {
        return typeRepository.findAllByOrderByPositionAsc().stream().map(Type::from).toList();
    }

    @Transactional(readOnly = true)
    public List<Center> centers() {
        return centerRepository.findAllByOrderByPositionAsc().stream().map(Center::from).toList();
    }

    @Transactional(readOnly = true)
    public Slots slots(String centerId, String serviceTypeId, LocalDate date) {
        ServiceCenter center = centerRepository.findById(centerId)
            .orElseThrow(() -> new ResourceNotFoundException("Service centre not found."));
        ServiceType type = typeRepository.findById(serviceTypeId == null ? "" : serviceTypeId).orElse(null);
        return computeSlots(center, type, date, null);
    }

    @Transactional
    public AppointmentView book(User user, CreateAppointmentRequest req, String idempotencyKey) {
        String key = idempotencyKey == null || idempotencyKey.isBlank() ? null : user.getId() + ":" + idempotencyKey.trim();
        if (key != null) {
            Optional<Appointment> existing = appointmentRepository.findByIdempotencyKey(key);
            if (existing.isPresent()) {
                return view(existing.get());
            }
        }

        ServiceType type = typeRepository.findById(req.serviceTypeId())
            .orElseThrow(() -> new IllegalArgumentException("Choose a service and a service centre."));
        ServiceCenter center = centerRepository.findByIdForUpdate(req.centerId())
            .orElseThrow(() -> new IllegalArgumentException("Choose a service and a service centre."));
        if (!center.getServiceTypeIds().contains(type.getId())) {
            throw new IllegalArgumentException(center.getName() + " doesn’t offer " + type.getName() + ".");
        }
        String vehicleClass = req.vehicle().vehicleClass();
        if (!"all".equals(type.getAppliesTo()) && !type.getAppliesTo().equals(vehicleClass)) {
            throw new IllegalArgumentException(type.getName() + " isn’t available for this vehicle type.");
        }
        User owner = userRepository.getReferenceById(user.getId());
        long upcoming = appointmentRepository.countByUserAndStatusInAndStartAtAfter(owner, UPCOMING, Instant.now());
        if (upcoming >= MAX_UPCOMING_PER_CUSTOMER) {
            throw new ConflictException("You already have " + MAX_UPCOMING_PER_CUSTOMER
                + " upcoming appointments. Cancel one to book another.", "too_many_upcoming");
        }
        checkSlot(center, type, req.start(), null);

        Instant now = Instant.now();
        Appointment a = new Appointment();
        a.setReference(newReference());
        a.setUser(owner);
        a.setCenter(center);
        a.setServiceType(type);
        a.setStartAt(req.start());
        a.setEndAt(req.start().plus(Duration.ofMinutes(type.getDurationMinutes())));
        a.setVehicleLabel(req.vehicle().label().trim());
        a.setVehicleRegistration(req.vehicle().registration().trim().toUpperCase(Locale.ROOT));
        a.setVehicleClass(vehicleClass);
        a.setContactPhone(req.contactPhone().trim());
        a.setNotes(req.notes() == null || req.notes().isBlank() ? null : req.notes().trim());
        a.setCreatedAt(now);
        a.setIdempotencyKey(key);
        a.addEvent(AppointmentStatus.BOOKED, now, null);
        appointmentRepository.saveAndFlush(a);
        return view(a);
    }

    @Transactional(readOnly = true)
    public List<AppointmentView> mine(User user) {
        return appointmentRepository.findByUserOrderByStartAtDesc(userRepository.getReferenceById(user.getId()))
            .stream().map(this::view).toList();
    }

    @Transactional
    public AppointmentView cancel(User user, Long id) {
        Appointment a = own(user, id);
        if (!canCustomerChange(a)) {
            throw new ConflictException("Appointments can only be cancelled online up to " + CHANGE_CUTOFF.toHours()
                + " hours before the slot. Please call the centre.", "too_late");
        }
        a.setStatus(AppointmentStatus.CANCELLED);
        a.addEvent(AppointmentStatus.CANCELLED, Instant.now(), "Cancelled by customer");
        return view(a);
    }

    @Transactional
    public AppointmentView reschedule(User user, Long id, Instant start) {
        Appointment a = own(user, id);
        if (!canCustomerChange(a)) {
            throw new ConflictException("Appointments can only be rescheduled online up to " + CHANGE_CUTOFF.toHours()
                + " hours before the slot. Please call the centre.", "too_late");
        }
        ServiceCenter center = centerRepository.findByIdForUpdate(a.getCenter().getId()).orElseThrow();
        checkSlot(center, a.getServiceType(), start, a.getId());

        String previous = WHEN.format(a.getStartAt().atZone(StoreClock.ZONE));
        a.setStartAt(start);
        a.setEndAt(start.plus(Duration.ofMinutes(a.getServiceType().getDurationMinutes())));
        // A reschedule needs the centre to confirm again.
        a.setStatus(AppointmentStatus.BOOKED);
        a.addEvent(AppointmentStatus.BOOKED, Instant.now(), "Rescheduled from " + previous);
        return view(a);
    }

    public AppointmentView view(Appointment a) {
        return AppointmentView.from(a, canCustomerChange(a));
    }

    public static boolean canCustomerChange(Appointment a) {
        return UPCOMING.contains(a.getStatus()) && Duration.between(Instant.now(), a.getStartAt()).compareTo(CHANGE_CUTOFF) >= 0;
    }

    /** Must run while holding the centre's row lock. Ignores {@code ignoreId} (the appointment being moved). */
    private void checkSlot(ServiceCenter center, ServiceType type, Instant start, Long ignoreId) {
        LocalDate date = start.atZone(StoreClock.ZONE).toLocalDate();
        Slots slots = computeSlots(center, type, date, ignoreId);
        Slot slot = slots.slots().stream().filter(s -> s.start().equals(start)).findFirst().orElse(null);
        if (slot == null) {
            throw new IllegalArgumentException(slots.closedReason() != null ? slots.closedReason() : "That time isn’t a bookable slot.");
        }
        if (!slot.available()) {
            throw new ConflictException("Sorry, that slot was just taken. Please pick another time.", "slot_taken",
                Map.of("start", "SLOT_TAKEN"));
        }
    }

    /**
     * A start time is free when, for the whole service duration, fewer bay-occupying
     * appointments overlap it than the centre has bays.
     */
    private Slots computeSlots(ServiceCenter center, ServiceType type, LocalDate date, Long ignoreId) {
        String typeId = type == null ? null : type.getId();
        if (type == null || !center.getServiceTypeIds().contains(type.getId())) {
            return new Slots(center.getId(), typeId, date, List.of(), "Unknown centre or service.");
        }
        int weekday = date.getDayOfWeek().getValue() % 7;
        if (center.getClosedWeekdays().contains(weekday)) {
            return new Slots(center.getId(), typeId, date, List.of(), "This centre is closed on that day.");
        }
        Instant now = Instant.now();
        LocalDate today = LocalDate.now(StoreClock.ZONE);
        if (date.isBefore(today) || date.isAfter(today.plusDays(BOOKING_WINDOW_DAYS))) {
            return new Slots(center.getId(), typeId, date, List.of(), "Bookings open up to " + BOOKING_WINDOW_DAYS + " days ahead.");
        }

        Instant dayStart = date.atTime(center.getOpensAt()).atZone(StoreClock.ZONE).toInstant();
        Instant dayEnd = date.atTime(center.getClosesAt()).atZone(StoreClock.ZONE).toInstant();
        List<Appointment> booked = appointmentRepository
            .findOverlapping(center.getId(), dayStart, dayEnd, AppointmentStatus.BLOCKING).stream()
            .filter(a -> !a.getId().equals(ignoreId))
            .toList();

        Duration duration = Duration.ofMinutes(type.getDurationMinutes());
        List<Slot> slots = new ArrayList<>();
        for (Instant s = dayStart; !s.plus(duration).isAfter(dayEnd); s = s.plus(Duration.ofMinutes(SLOT_MINUTES))) {
            Instant start = s;
            Instant end = s.plus(duration);
            long busy = booked.stream().filter(a -> a.getStartAt().isBefore(end) && a.getEndAt().isAfter(start)).count();
            boolean available = !start.isBefore(now.plus(LEAD_TIME)) && busy < center.getBays();
            slots.add(new Slot(start, end, available));
        }
        return new Slots(center.getId(), typeId, date, slots, null);
    }

    private Appointment own(User user, Long id) {
        // Locked: cancel and reschedule must not race a staff status change (see AdminAppointmentService).
        return appointmentRepository.findByIdAndUserIdForUpdate(id, user.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Appointment not found."));
    }

    private String newReference() {
        String ref;
        do {
            ref = "SRV-" + (10_000 + RANDOM.nextInt(90_000));
        } while (appointmentRepository.existsByReference(ref));
        return ref;
    }
}
