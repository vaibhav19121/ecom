package com.app.ecom.controller;

import com.app.ecom.common.response.Paginated;
import com.app.ecom.dto.admin.DashboardResponse;
import com.app.ecom.dto.order.AdminOrderResponses;
import com.app.ecom.dto.order.UpdateOrderStatusRequest;
import com.app.ecom.entity.User;
import com.app.ecom.enums.FulfillmentStatus;
import com.app.ecom.enums.PaymentStatus;
import com.app.ecom.service.AdminOrderService;
import com.app.ecom.service.DashboardService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@Tag(name = "Admin – Orders", description = "Order management and the dashboard (ADMIN only)")
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminOrderController {

    private final AdminOrderService adminOrderService;
    private final DashboardService dashboardService;

    /** Examples: ?q=ORD-48, ?paymentStatus=paid&fulfillmentStatus=processing, ?from=2026-11-01&to=2026-11-30&sort=total:desc */
    @GetMapping("/orders")
    public Paginated<AdminOrderResponses.Summary> list(
        @RequestParam(required = false) String q,
        @RequestParam(required = false) String paymentStatus,
        @RequestParam(required = false) String fulfillmentStatus,
        @RequestParam(required = false) LocalDate from,
        @RequestParam(required = false) LocalDate to,
        @RequestParam(required = false) String sort,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "10") int pageSize
    ) {
        return adminOrderService.list(new AdminOrderService.Filters(
            q,
            paymentStatus == null || paymentStatus.isBlank() ? null : PaymentStatus.fromValue(paymentStatus),
            fulfillmentStatus == null || fulfillmentStatus.isBlank() ? null : FulfillmentStatus.fromValue(fulfillmentStatus),
            from, to, sort, page, pageSize
        ));
    }

    @GetMapping("/orders/{orderId}")
    public AdminOrderResponses.Detail get(@PathVariable String orderId) {
        return adminOrderService.get(orderId);
    }

    @PatchMapping("/orders/{orderId}/status")
    public AdminOrderResponses.Detail updateStatus(
        @PathVariable String orderId,
        @Valid @RequestBody UpdateOrderStatusRequest request,
        @AuthenticationPrincipal User admin
    ) {
        return adminOrderService.updateStatus(orderId, request.status(), request.note(), admin);
    }

    @GetMapping("/dashboard")
    public DashboardResponse dashboard(@RequestParam(defaultValue = "30") int days) {
        return dashboardService.dashboard(days);
    }
}
