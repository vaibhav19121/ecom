package com.app.ecom.repository;

import com.app.ecom.entity.Order;
import com.app.ecom.entity.User;
import com.app.ecom.enums.PaymentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, String>, JpaSpecificationExecutor<Order> {

    Page<Order> findByUserOrderByCreatedAtDesc(User user, Pageable pageable);

    Optional<Order> findByIdAndUser(String id, User user);

    Optional<Order> findByIdempotencyKey(String key);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.paymentSessionId = :sessionId")
    Optional<Order> findByPaymentSessionIdForUpdate(@Param("sessionId") String sessionId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") String id);

    /** Rows of [Long userId, Long orderCount, BigDecimal totalPaid]. */
    @Query("""
        SELECT o.user.id, COUNT(o), COALESCE(SUM(CASE WHEN o.paymentStatus = com.app.ecom.enums.PaymentStatus.PAID THEN o.total ELSE 0 END), 0)
        FROM Order o WHERE o.user.id IN :userIds GROUP BY o.user.id
        """)
    List<Object[]> statsForUsers(@Param("userIds") Collection<Long> userIds);

    List<Order> findTop5ByUserIdOrderByCreatedAtDesc(Long userId);

    List<Order> findTop6ByOrderByCreatedAtDesc();

    /** Rows of [Instant createdAt, BigDecimal total] for orders with the given payment status. */
    @Query("SELECT o.createdAt, o.total FROM Order o WHERE o.paymentStatus = :status AND o.createdAt >= :from AND o.createdAt < :to")
    List<Object[]> totalsBetween(@Param("status") PaymentStatus status, @Param("from") Instant from, @Param("to") Instant to);

    @Query("""
        SELECT COUNT(o) FROM Order o
        WHERE o.paymentStatus = com.app.ecom.enums.PaymentStatus.PAID
          AND o.fulfillmentStatus NOT IN (com.app.ecom.enums.FulfillmentStatus.DELIVERED, com.app.ecom.enums.FulfillmentStatus.CANCELLED)
        """)
    long countOpenFulfillment();

    /** Rows of [String productId, String name, Long units, BigDecimal revenue], best sellers first. */
    @Query("""
        SELECT l.product.id, MAX(l.productName), SUM(l.quantity), SUM(l.lineTotal)
        FROM OrderLine l
        WHERE l.order.paymentStatus = com.app.ecom.enums.PaymentStatus.PAID AND l.order.createdAt >= :from AND l.order.createdAt < :to
        GROUP BY l.product.id ORDER BY SUM(l.lineTotal) DESC
        """)
    List<Object[]> topProducts(@Param("from") Instant from, @Param("to") Instant to, Pageable pageable);

    /** Line-level rows of paid orders in [from, to): [orderId, createdAt, orderTotal, userId, productId, productName, category, quantity, lineTotal]. */
    @Query("""
        SELECT o.id, o.createdAt, o.total, o.user.id, l.product.id, l.productName, l.category, l.quantity, l.lineTotal
        FROM OrderLine l JOIN l.order o
        WHERE o.paymentStatus = com.app.ecom.enums.PaymentStatus.PAID AND o.createdAt >= :from AND o.createdAt < :to
        """)
    List<Object[]> paidLinesBetween(@Param("from") Instant from, @Param("to") Instant to);

    /** Rows of [userId, paid order count] up to an instant, for the given users. */
    @Query("""
        SELECT o.user.id, COUNT(o) FROM Order o
        WHERE o.paymentStatus = com.app.ecom.enums.PaymentStatus.PAID AND o.createdAt < :to AND o.user.id IN :userIds
        GROUP BY o.user.id
        """)
    List<Object[]> paidOrderCounts(@Param("userIds") Collection<Long> userIds, @Param("to") Instant to);

    @Query("SELECT COUNT(l) > 0 FROM OrderLine l WHERE l.product.id = :productId")
    boolean productHasBeenOrdered(@Param("productId") String productId);
}
