package com.app.ecom.controller;

import com.app.ecom.common.response.Paginated;
import com.app.ecom.dto.service.CreateAppointmentRequest;
import com.app.ecom.dto.service.RescheduleRequest;
import com.app.ecom.dto.service.ServiceResponses.*;
import com.app.ecom.dto.service.UpdateAppointmentStatusRequest;
import com.app.ecom.entity.User;
import com.app.ecom.enums.AppointmentStatus;
import com.app.ecom.service.AdminAppointmentService;
import com.app.ecom.service.ServiceBookingService;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@Tag(name = "Service booking", description = "Service centres, slots and appointments")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ServiceBookingController {

    private final ServiceBookingService bookingService;
    private final AdminAppointmentService adminService;

    @SecurityRequirements
    @GetMapping("/service-types")
    public List<Type> types() {
        return bookingService.types();
    }

    @SecurityRequirements
    @GetMapping("/service-centers")
    public List<Center> centers() {
        return bookingService.centers();
    }

    @SecurityRequirements
    @GetMapping("/service-centers/{centerId}/slots")
    public Slots slots(@PathVariable String centerId, @RequestParam LocalDate date, @RequestParam(required = false) String serviceTypeId) {
        return bookingService.slots(centerId, serviceTypeId, date);
    }

    @PostMapping("/appointments")
    public ResponseEntity<AppointmentView> book(
        @AuthenticationPrincipal User user,
        @Valid @RequestBody CreateAppointmentRequest request,
        @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bookingService.book(user, request, idempotencyKey));
    }

    @GetMapping("/appointments/me")
    public List<AppointmentView> mine(@AuthenticationPrincipal User user) {
        return bookingService.mine(user);
    }

    @PatchMapping("/appointments/{appointmentId}/cancel")
    public AppointmentView cancel(@AuthenticationPrincipal User user, @PathVariable Long appointmentId) {
        return bookingService.cancel(user, appointmentId);
    }

    @PatchMapping("/appointments/{appointmentId}/reschedule")
    public AppointmentView reschedule(
        @AuthenticationPrincipal User user,
        @PathVariable Long appointmentId,
        @Valid @RequestBody RescheduleRequest request
    ) {
        return bookingService.reschedule(user, appointmentId, request.start());
    }

    /** Admins and service staff. */
    @PreAuthorize("hasAnyRole('ADMIN', 'SERVICE_STAFF')")
    @GetMapping("/admin/appointments")
    public Paginated<AdminAppointmentView> adminList(
        @RequestParam(required = false) String q,
        @RequestParam(required = false) String centerId,
        @RequestParam(required = false) String status,
        @RequestParam(required = false) LocalDate from,
        @RequestParam(required = false) LocalDate to,
        @RequestParam(required = false) String sort,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "15") int pageSize
    ) {
        return adminService.list(new AdminAppointmentService.Filters(
            q, centerId, status == null || status.isBlank() ? null : AppointmentStatus.fromValue(status),
            from, to, sort, page, pageSize));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'SERVICE_STAFF')")
    @PatchMapping("/admin/appointments/{appointmentId}/status")
    public AdminAppointmentView adminUpdateStatus(
        @PathVariable Long appointmentId,
        @Valid @RequestBody UpdateAppointmentStatusRequest request,
        @AuthenticationPrincipal User actor
    ) {
        return adminService.updateStatus(appointmentId, request.status(), request.note(), actor);
    }
}
