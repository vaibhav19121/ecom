package com.app.ecom.controller;

import com.app.ecom.common.ratelimit.RateLimiter;
import com.app.ecom.common.response.Paginated;
import com.app.ecom.dto.order.*;
import com.app.ecom.entity.User;
import com.app.ecom.service.OrderService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;

@Tag(name = "Orders", description = "Checkout, payment and the customer's orders")
@RestController
@RequestMapping("/api")
public class OrderController {

    private final OrderService orderService;
    private final RateLimiter rateLimiter;
    private final int checkoutPerMinute;

    public OrderController(OrderService orderService, RateLimiter rateLimiter,
                           @Value("${app.rate-limit.checkout-per-minute:10}") int checkoutPerMinute) {
        this.orderService = orderService;
        this.rateLimiter = rateLimiter;
        this.checkoutPerMinute = checkoutPerMinute;
    }

    /** The Idempotency-Key header makes a double-clicked or retried submit create only one order. */
    @PostMapping("/orders")
    public ResponseEntity<CreateOrderResponse> create(
        @AuthenticationPrincipal User user,
        @Valid @RequestBody CreateOrderRequest request,
        @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey
    ) {
        rateLimiter.check("checkout", String.valueOf(user.getId()), checkoutPerMinute, Duration.ofMinutes(1),
            "Too many checkout attempts. Please wait a minute and try again.");
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.create(user, request, idempotencyKey));
    }

    @GetMapping("/orders/{orderId}")
    public OrderResponse get(@AuthenticationPrincipal User user, @PathVariable String orderId) {
        return orderService.get(orderId, user);
    }

    /** Starts a new payment attempt for an unpaid order. */
    @PostMapping("/orders/{orderId}/payment")
    public PaymentSessionResponse retryPayment(@AuthenticationPrincipal User user, @PathVariable String orderId) {
        return orderService.retryPayment(orderId, user);
    }

    @GetMapping("/users/me/orders")
    public Paginated<OrderSummaryResponse> mine(
        @AuthenticationPrincipal User user,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "5") int pageSize
    ) {
        return orderService.listMine(user, page, pageSize);
    }

    /**
     * Development stand-in for the payment provider (its hosted page plus webhook).
     * Disabled with PAYMENT_SIMULATOR_ENABLED=false; replace with the provider's signed webhook.
     */
    @PostMapping("/payments/{sessionId}/simulate")
    public ResponseEntity<Void> simulate(
        @AuthenticationPrincipal User user,
        @PathVariable String sessionId,
        @Valid @RequestBody SimulatePaymentRequest request
    ) {
        orderService.simulatePayment(sessionId, "success".equals(request.outcome()), user);
        return ResponseEntity.noContent().build();
    }
}
