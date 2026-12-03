package com.app.ecom.dto.admin;

import com.app.ecom.enums.ProductCategory;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Analytics shapes. Every number is computed on the server from paid orders. */
public final class AnalyticsResponses {

    private AnalyticsResponses() {
    }

    /** {@code previous}: same metric over the previous period of equal length; null when not comparable. */
    public record Kpi(BigDecimal value, BigDecimal previous) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Overview(
        String currency, LocalDate from, LocalDate to, ProductCategory category,
        Kpi revenue, Kpi orders, Kpi averageOrderValue, Kpi unitsSold, Kpi newCustomers, Kpi repeatCustomerRate,
        Map<String, String> definitions
    ) {
    }

    public record RevenuePoint(LocalDate period, BigDecimal revenue, long orders) {
    }

    public record Revenue(String currency, String interval, List<RevenuePoint> points) {
    }

    public record ProductRow(String productId, String name, ProductCategory category, long units, BigDecimal revenue,
                             BigDecimal revenueShare) {
    }

    public record Products(String currency, List<ProductRow> rows) {
    }

    public record CustomerPoint(LocalDate period, long newCustomers, long payingCustomers) {
    }

    public record Customers(String interval, List<CustomerPoint> points) {
    }
}
