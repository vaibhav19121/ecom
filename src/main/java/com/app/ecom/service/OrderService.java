package com.app.ecom.service;

import com.app.ecom.common.exception.ConflictException;
import com.app.ecom.common.exception.ResourceNotFoundException;
import com.app.ecom.common.response.Paginated;
import com.app.ecom.dto.cart.CartResponse;
import com.app.ecom.dto.order.*;
import com.app.ecom.entity.*;
import com.app.ecom.enums.*;
import com.app.ecom.repository.OrderRepository;
import com.app.ecom.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;

/**
 * Checkout and the customer's orders. The server re-prices the cart, holds stock under row
 * locks, and only the payment provider (here: the simulator) can mark an order paid.
 */
@Service
@RequiredArgsConstructor
public class OrderService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final CartService cartService;
    private final InventoryLocks inventoryLocks;

    @Value("${app.payments.simulator-enabled:true}")
    private boolean simulatorEnabled;

    @Transactional
    public CreateOrderResponse create(User user, CreateOrderRequest request, String idempotencyKey) {
        String key = idempotencyKey == null || idempotencyKey.isBlank() ? null : user.getId() + ":" + idempotencyKey.trim();
        if (key != null) {
            Optional<Order> previous = orderRepository.findByIdempotencyKey(key);
            if (previous.isPresent()) {
                return response(previous.get());
            }
        }

        Cart cart = cartService.cartFor(user);
        CartResponse priced = cartService.view(cart);
        if (priced.items().isEmpty()) {
            throw new IllegalArgumentException("Your cart is empty.");
        }
        if (priced.items().stream().anyMatch(i -> i.availability() == ProductAvailability.OUT_OF_STOCK)) {
            throw new ConflictException("Some items in your cart are out of stock. Review your cart and try again.", "out_of_stock");
        }
        if (!priced.version().equals(request.cartVersion())) {
            throw staleCart();
        }

        // Lock and reload the products, then re-check prices and stock against the current rows.
        Map<String, Product> products = inventoryLocks.lock(priced.items().stream().map(CartResponse.Line::productId).toList());

        Order order = new Order();
        order.setId(newOrderId());
        order.setUser(userRepository.getReferenceById(user.getId()));
        Instant now = Instant.now();
        order.setCreatedAt(now);

        int position = 0;
        for (CartResponse.Line item : priced.items()) {
            Product p = products.get(item.productId());
            if (p == null || p.getStatus() != ProductStatus.PUBLISHED || p.getPrice().compareTo(item.unitPrice()) != 0) {
                throw staleCart();
            }
            int reserved = 0;
            if (p.getAvailability() == ProductAvailability.IN_STOCK) {
                if (p.getStock() < item.quantity()) {
                    throw new ConflictException(p.getStock() <= 0
                        ? p.getName() + " just sold out. Remove it from your cart to continue."
                        : "Only " + p.getStock() + " of " + p.getName() + " left. Reduce the quantity to continue.", "insufficient_stock");
                }
                p.setStock(p.getStock() - item.quantity());
                reserved = item.quantity();
            }
            OrderLine line = new OrderLine();
            line.setOrder(order);
            line.setPosition(position++);
            line.setProduct(p);
            line.setSku(p.getSku());
            line.setProductName(p.getName());
            line.setBrand(p.getBrand());
            line.setCategory(p.getCategory());
            line.setIcon(p.getIcon());
            line.setTint(p.getTint());
            line.setImageUrl(p.getImageUrl());
            line.setQuantity(item.quantity());
            line.setUnitPrice(item.unitPrice());
            line.setLineTotal(item.lineTotal());
            line.setReservedQuantity(reserved);
            order.getLines().add(line);
        }

        CartResponse.Pricing pricing = priced.pricing();
        order.setCurrency(pricing.currency());
        order.setSubtotal(pricing.subtotal());
        order.setDiscount(pricing.discount());
        order.setTax(pricing.tax());
        order.setTaxRatePercent(pricing.taxRatePercent());
        order.setShipping(pricing.shipping());
        order.setTotal(pricing.total());
        order.setPromoCode(priced.promoCode());

        CreateOrderRequest.Address a = request.shippingAddress();
        order.setShippingAddress(new ShippingAddress(a.fullName().trim(), a.phone().trim(), a.line1().trim(),
            a.line2() == null || a.line2().isBlank() ? null : a.line2().trim(), a.city().trim(), a.state(), a.pincode().trim()));
        order.setPaymentMethod(request.paymentMethod());
        order.setPaymentSessionId(newSessionId());
        order.setIdempotencyKey(key);
        order.addEvent("fulfillment", FulfillmentStatus.PLACED.value(), now, null);
        order.addEvent("payment", PaymentStatus.PENDING.value(), now, null);

        orderRepository.saveAndFlush(order);
        return response(order);
    }

    /**
     * Stands in for the payment provider's hosted page and its webhook. A real integration
     * replaces this with a signed webhook endpoint; switch it off with PAYMENT_SIMULATOR_ENABLED=false.
     */
    @Transactional
    public void simulatePayment(String sessionId, boolean success, User user) {
        if (!simulatorEnabled) {
            throw new ResourceNotFoundException("Not found.");
        }
        Order order = orderRepository.findByPaymentSessionIdForUpdate(sessionId)
            .filter(o -> o.getUser().getId().equals(user.getId()))
            .filter(o -> o.getPaymentStatus() != PaymentStatus.PAID)
            .orElseThrow(() -> new ResourceNotFoundException("Payment session not found or already completed."));
        if (success) {
            markPaid(order);
        } else {
            order.setPaymentStatus(PaymentStatus.FAILED);
            order.addEvent("payment", PaymentStatus.FAILED.value(), Instant.now(), "Payment was declined by the bank");
        }
    }

    /** What the payment provider's webhook will call once it confirms a payment. */
    @Transactional
    public void markPaid(Order order) {
        Instant now = Instant.now();
        order.setPaymentStatus(PaymentStatus.PAID);
        order.setPaymentSessionId(null);
        order.addEvent("payment", PaymentStatus.PAID.value(), now, null);
        if (order.getFulfillmentStatus() == FulfillmentStatus.PLACED) {
            order.setFulfillmentStatus(FulfillmentStatus.PROCESSING);
            order.addEvent("fulfillment", FulfillmentStatus.PROCESSING.value(), now, null);
        }
        // Cart first, then products: the same lock order as checkout (user row, then product rows).
        cartService.removeOrdered(order);
        Map<String, Product> products = inventoryLocks.lock(order.getLines().stream().map(l -> l.getProduct().getId()).toList());
        order.getLines().forEach(l -> {
            Product p = products.get(l.getProduct().getId());
            p.setUnitsSold(p.getUnitsSold() + l.getQuantity());
        });
    }

    @Transactional
    public PaymentSessionResponse retryPayment(String orderId, User user) {
        Order order = orderRepository.findByIdForUpdate(orderId)
            .filter(o -> o.getUser().getId().equals(user.getId()))
            .orElseThrow(() -> new ResourceNotFoundException("Order not found."));
        if (order.getPaymentStatus() == PaymentStatus.PAID || order.getPaymentStatus() == PaymentStatus.REFUNDED
            || order.getFulfillmentStatus() == FulfillmentStatus.CANCELLED) {
            throw new ConflictException("This order does not need payment.");
        }
        order.setPaymentSessionId(newSessionId());
        order.setPaymentStatus(PaymentStatus.PENDING);
        order.addEvent("payment", PaymentStatus.PENDING.value(), Instant.now(), "Payment retried");
        return session(order);
    }

    /** 404 (not 403) for other users' orders, so ids can't be probed. */
    @Transactional(readOnly = true)
    public OrderResponse get(String orderId, User user) {
        return orderRepository.findByIdAndUser(orderId, userRepository.getReferenceById(user.getId()))
            .map(OrderResponse::from)
            .orElseThrow(() -> new ResourceNotFoundException("Order not found."));
    }

    @Transactional(readOnly = true)
    public Paginated<OrderSummaryResponse> listMine(User user, int page, int pageSize) {
        int size = Math.min(20, Math.max(1, pageSize));
        var result = orderRepository.findByUserOrderByCreatedAtDesc(
            userRepository.getReferenceById(user.getId()), PageRequest.of(Math.max(1, page) - 1, size));
        return Paginated.from(result, OrderSummaryResponse::from);
    }

    private static ConflictException staleCart() {
        return new ConflictException("Prices or items in your cart changed. Please review the updated total and confirm again.",
            "cart_stale", Map.of("cart", "stale"));
    }

    private static CreateOrderResponse response(Order order) {
        return new CreateOrderResponse(OrderResponse.from(order), session(order));
    }

    private static PaymentSessionResponse session(Order order) {
        return new PaymentSessionResponse(order.getPaymentSessionId(), order.getTotal(), order.getCurrency());
    }

    private String newOrderId() {
        String id;
        do {
            id = "ORD-" + (100_000 + RANDOM.nextInt(900_000));
        } while (orderRepository.existsById(id));
        return id;
    }

    private static String newSessionId() {
        byte[] bytes = new byte[9];
        RANDOM.nextBytes(bytes);
        return "pay_" + HexFormat.of().formatHex(bytes);
    }

}
