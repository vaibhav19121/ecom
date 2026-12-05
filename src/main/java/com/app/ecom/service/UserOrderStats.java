package com.app.ecom.service;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Order figures shown next to users in the admin panel. Implemented by the orders module. */
public interface UserOrderStats {

    record Stats(long orderCount, BigDecimal totalSpent) {
        public static final Stats EMPTY = new Stats(0, BigDecimal.ZERO);
    }

    /** Order count and total paid, keyed by user id. Users without orders may be missing. */
    Map<Long, Stats> forUsers(Collection<Long> userIds);

    /** The user's latest orders, in the admin order-summary shape. */
    List<?> recentOrders(Long userId);
}
