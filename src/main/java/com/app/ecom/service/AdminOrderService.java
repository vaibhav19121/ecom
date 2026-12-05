package com.app.ecom.service;

import com.app.ecom.common.exception.ConflictException;
import com.app.ecom.common.exception.ResourceNotFoundException;
import com.app.ecom.common.response.Paginated;
import com.app.ecom.config.StoreClock;
import com.app.ecom.dto.order.AdminOrderResponses;
import com.app.ecom.entity.Order;
import com.app.ecom.entity.Product;
import com.app.ecom.entity.User;
import com.app.ecom.enums.FulfillmentStatus;
import com.app.ecom.enums.PaymentStatus;
import com.app.ecom.repository.OrderRepository;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Order management for admins. Status changes follow {@link FulfillmentStatus#next()} and are audited. */
@Service
@RequiredArgsConstructor
public class AdminOrderService {

    private final OrderRepository orderRepository;
    private final AuditService auditService;
    private final InventoryLocks inventoryLocks;

    public record Filters(String q, PaymentStatus paymentStatus, FulfillmentStatus fulfillmentStatus,
                          LocalDate from, LocalDate to, String sort, int page, int pageSize) {
    }

    @Transactional(readOnly = true)
    public Paginated<AdminOrderResponses.Summary> list(Filters f) {
        String[] parts = f.sort() == null ? new String[0] : f.sort().split(":");
        String field = parts.length > 0 && List.of("createdAt", "total", "id").contains(parts[0]) ? parts[0] : "createdAt";
        boolean asc = parts.length > 1 && parts[1].equals("asc");
        Sort sort = Sort.by(asc ? Sort.Direction.ASC : Sort.Direction.DESC, field).and(Sort.by("id"));
        int size = Math.min(100, Math.max(1, f.pageSize()));
        var page = orderRepository.findAll(matching(f), PageRequest.of(Math.max(1, f.page()) - 1, size, sort));
        return Paginated.from(page, AdminOrderResponses.Summary::from);
    }

    @Transactional(readOnly = true)
    public AdminOrderResponses.Detail get(String id) {
        return AdminOrderResponses.Detail.from(find(id));
    }

    @Transactional
    public AdminOrderResponses.Detail updateStatus(String id, FulfillmentStatus target, String note, User admin) {
        Order order = orderRepository.findByIdForUpdate(id).orElseThrow(() -> new ResourceNotFoundException("Order not found."));
        FulfillmentStatus current = order.getFulfillmentStatus();
        if (!current.canMoveTo(target)) {
            throw new ConflictException("Can’t move an order from “" + current.label() + "” to “" + target.label() + "”.", "invalid_transition");
        }
        if (target != FulfillmentStatus.CANCELLED && order.getPaymentStatus() != PaymentStatus.PAID) {
            throw new ConflictException("This order hasn’t been paid yet, so it can’t be fulfilled.", "not_paid");
        }

        Instant now = Instant.now();
        order.setFulfillmentStatus(target);
        order.addEvent("fulfillment", target.value(), now, note == null || note.isBlank() ? null : note.trim());

        if (target == FulfillmentStatus.CANCELLED) {
            // Put held units back on sale, under the product locks checkout uses.
            var held = order.getLines().stream().filter(l -> l.getReservedQuantity() > 0).toList();
            var products = inventoryLocks.lock(held.stream().map(l -> l.getProduct().getId()).toList());
            held.forEach(line -> {
                Product p = products.get(line.getProduct().getId());
                p.setStock(p.getStock() + line.getReservedQuantity());
                line.setReservedQuantity(0);
            });
            order.setPaymentSessionId(null);
            if (order.getPaymentStatus() == PaymentStatus.PAID) {
                // A real integration issues the refund through the payment provider here.
                order.setPaymentStatus(PaymentStatus.REFUNDED);
                order.addEvent("payment", PaymentStatus.REFUNDED.value(), now, null);
            }
        }
        auditService.record(admin, "order.status", "order", id, current.label() + " → " + target.label());
        return AdminOrderResponses.Detail.from(order);
    }

    private Order find(String id) {
        return orderRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Order not found."));
    }

    private static Specification<Order> matching(Filters f) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (f.q() != null && !f.q().isBlank()) {
                Join<Order, User> user = root.join("user");
                String like = "%" + f.q().trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                    cb.like(cb.lower(root.get("id")), like),
                    cb.like(cb.lower(user.get("name")), like),
                    cb.like(cb.lower(user.get("email")), like)
                ));
            }
            if (f.paymentStatus() != null) {
                predicates.add(cb.equal(root.get("paymentStatus"), f.paymentStatus()));
            }
            if (f.fulfillmentStatus() != null) {
                predicates.add(cb.equal(root.get("fulfillmentStatus"), f.fulfillmentStatus()));
            }
            if (f.from() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), f.from().atStartOfDay(StoreClock.ZONE).toInstant()));
            }
            if (f.to() != null) {
                predicates.add(cb.lessThan(root.get("createdAt"), f.to().plusDays(1).atStartOfDay(StoreClock.ZONE).toInstant()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
