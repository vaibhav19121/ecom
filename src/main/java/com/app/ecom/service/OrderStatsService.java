package com.app.ecom.service;

import com.app.ecom.dto.order.AdminOrderResponses;
import com.app.ecom.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

/** Order figures used by the admin users and products pages. */
@Service
@RequiredArgsConstructor
public class OrderStatsService implements UserOrderStats, ProductOrderHistory {

    private final OrderRepository orderRepository;

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Stats> forUsers(Collection<Long> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Stats> stats = new HashMap<>();
        for (Object[] row : orderRepository.statsForUsers(userIds)) {
            stats.put((Long) row[0], new Stats((Long) row[1], (BigDecimal) row[2]));
        }
        return stats;
    }

    @Override
    @Transactional(readOnly = true)
    public List<?> recentOrders(Long userId) {
        return orderRepository.findTop5ByUserIdOrderByCreatedAtDesc(userId).stream()
            .map(AdminOrderResponses.Summary::from).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasBeenOrdered(String productId) {
        return orderRepository.productHasBeenOrdered(productId);
    }
}
