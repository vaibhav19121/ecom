package com.app.ecom.service;

import com.app.ecom.config.StoreClock;
import com.app.ecom.dto.admin.DashboardResponse;
import com.app.ecom.dto.order.AdminOrderResponses;
import com.app.ecom.enums.PaymentStatus;
import com.app.ecom.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

/** Aggregated server-side: the browser never downloads every order to compute KPIs. */
@Service
@RequiredArgsConstructor
public class DashboardService {

    private final OrderRepository orderRepository;

    public record Totals(BigDecimal revenue, long orders) {
        BigDecimal average() {
            return orders == 0 ? BigDecimal.ZERO : revenue.divide(BigDecimal.valueOf(orders), 0, RoundingMode.HALF_UP);
        }
    }

    /** The last {@code days} calendar days in store time, today included. */
    @Transactional(readOnly = true)
    public DashboardResponse dashboard(int requestedDays) {
        int days = Math.min(90, Math.max(7, requestedDays));
        LocalDate today = LocalDate.now(StoreClock.ZONE);
        LocalDate firstDay = today.minusDays(days - 1L);
        Instant start = firstDay.atStartOfDay(StoreClock.ZONE).toInstant();
        Instant end = today.plusDays(1).atStartOfDay(StoreClock.ZONE).toInstant();
        Instant previousStart = firstDay.minusDays(days).atStartOfDay(StoreClock.ZONE).toInstant();

        Map<LocalDate, BigDecimal> revenueByDay = new TreeMap<>();
        Map<LocalDate, Long> ordersByDay = new HashMap<>();
        Totals current = totals(start, end, revenueByDay, ordersByDay);
        Totals previous = totals(previousStart, start, null, null);

        List<DashboardResponse.Day> daily = new ArrayList<>();
        for (LocalDate d = firstDay; !d.isAfter(today); d = d.plusDays(1)) {
            daily.add(new DashboardResponse.Day(d, revenueByDay.getOrDefault(d, BigDecimal.ZERO), ordersByDay.getOrDefault(d, 0L)));
        }

        List<DashboardResponse.TopProduct> top = orderRepository.topProducts(start, end, PageRequest.of(0, 6)).stream()
            .map(r -> new DashboardResponse.TopProduct((String) r[0], (String) r[1], ((Number) r[2]).longValue(), (BigDecimal) r[3]))
            .toList();

        return new DashboardResponse(
            "INR",
            days,
            new DashboardResponse.Kpi(current.revenue(), previous.revenue()),
            new DashboardResponse.Kpi(BigDecimal.valueOf(current.orders()), BigDecimal.valueOf(previous.orders())),
            new DashboardResponse.Kpi(current.average(), previous.orders() == 0 ? null : previous.average()),
            orderRepository.countOpenFulfillment(),
            daily,
            top,
            orderRepository.findTop6ByOrderByCreatedAtDesc().stream().map(AdminOrderResponses.Summary::from).toList()
        );
    }

    /** Paid revenue and order count between two instants, optionally broken down by store-local day. */
    public Totals totals(Instant from, Instant to, Map<LocalDate, BigDecimal> revenueByDay, Map<LocalDate, Long> ordersByDay) {
        BigDecimal revenue = BigDecimal.ZERO;
        long count = 0;
        for (Object[] row : orderRepository.totalsBetween(PaymentStatus.PAID, from, to)) {
            BigDecimal total = (BigDecimal) row[1];
            revenue = revenue.add(total);
            count++;
            if (revenueByDay != null) {
                LocalDate day = ((Instant) row[0]).atZone(StoreClock.ZONE).toLocalDate();
                revenueByDay.merge(day, total, BigDecimal::add);
                ordersByDay.merge(day, 1L, Long::sum);
            }
        }
        return new Totals(revenue, count);
    }
}
