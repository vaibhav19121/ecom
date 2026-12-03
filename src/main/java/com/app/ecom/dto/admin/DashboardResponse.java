package com.app.ecom.dto.admin;

import com.app.ecom.dto.order.AdminOrderResponses;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Matches the storefront's DashboardData. Revenue counts paid orders only. */
public record DashboardResponse(
    String currency,
    int periodDays,
    Kpi revenue,
    Kpi paidOrders,
    Kpi averageOrderValue,
    long openFulfillment,
    List<Day> daily,
    List<TopProduct> topProducts,
    List<AdminOrderResponses.Summary> recentOrders
) {

    /** {@code previous} is the same metric over the previous period of equal length; null when not comparable. */
    public record Kpi(BigDecimal value, BigDecimal previous) {
    }

    public record Day(LocalDate date, BigDecimal revenue, long orders) {
    }

    public record TopProduct(String productId, String name, long units, BigDecimal revenue) {
    }
}
