package com.app.ecom.service;

import com.app.ecom.config.StoreClock;
import com.app.ecom.dto.admin.AnalyticsResponses.*;
import com.app.ecom.enums.ProductCategory;
import com.app.ecom.enums.Role;
import com.app.ecom.repository.OrderRepository;
import com.app.ecom.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Store analytics. Metric definitions live here, in one place, and are returned with the
 * overview so the dashboard and reports can't drift apart. Days are store-local (IST).
 */
@Service
@RequiredArgsConstructor
public class AnalyticsService {

    public static final int MAX_RANGE_DAYS = 366;

    public static final Map<String, String> DEFINITIONS = Map.of(
        "revenue", "Sum of paid order totals (after discount, including GST and shipping), by order date. "
            + "With a category filter: sum of that category's line totals (before discount, GST and shipping).",
        "orders", "Paid orders placed in the period (with a category filter: paid orders containing that category).",
        "averageOrderValue", "Revenue ÷ orders.",
        "unitsSold", "Units in paid orders.",
        "newCustomers", "Customer accounts created in the period.",
        "repeatCustomerRate", "Share of customers who paid in the period and have at least two paid orders to date.",
        "excluded", "Pending, failed and refunded orders are excluded. Conversion rate needs storefront visit tracking, which isn't collected yet."
    );

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;

    /** An inclusive range of store-local days. */
    public record Range(LocalDate from, LocalDate to) {

        public static Range of(LocalDate from, LocalDate to) {
            LocalDate today = LocalDate.now(StoreClock.ZONE);
            LocalDate end = to == null ? today : to;
            LocalDate start = from == null ? end.minusDays(29) : from;
            if (start.isAfter(end)) {
                throw new IllegalArgumentException("'from' must be on or before 'to'.");
            }
            if (ChronoUnit.DAYS.between(start, end) + 1 > MAX_RANGE_DAYS) {
                throw new IllegalArgumentException("Choose a range of at most " + MAX_RANGE_DAYS + " days.");
            }
            return new Range(start, end);
        }

        long days() {
            return ChronoUnit.DAYS.between(from, to) + 1;
        }

        Range previous() {
            return new Range(from.minusDays(days()), from.minusDays(1));
        }

        Instant startInstant() {
            return from.atStartOfDay(StoreClock.ZONE).toInstant();
        }

        Instant endInstant() {
            return to.plusDays(1).atStartOfDay(StoreClock.ZONE).toInstant();
        }
    }

    private record Line(String orderId, LocalDate day, BigDecimal orderTotal, Long userId, String productId,
                        String productName, ProductCategory category, int quantity, BigDecimal lineTotal) {
    }

    private record Totals(BigDecimal revenue, long orders, long units, Set<Long> customers) {
        BigDecimal average() {
            return orders == 0 ? BigDecimal.ZERO : revenue.divide(BigDecimal.valueOf(orders), 0, RoundingMode.HALF_UP);
        }
    }

    @Transactional(readOnly = true)
    public Overview overview(Range range, ProductCategory category) {
        Totals now = totals(lines(range, category), category);
        Range prevRange = range.previous();
        Totals prev = totals(lines(prevRange, category), category);
        long signups = signups(range).size();
        long prevSignups = signups(prevRange).size();
        return new Overview(
            "INR", range.from(), range.to(), category,
            new Kpi(now.revenue(), prev.revenue()),
            new Kpi(BigDecimal.valueOf(now.orders()), BigDecimal.valueOf(prev.orders())),
            new Kpi(now.average(), prev.orders() == 0 ? null : prev.average()),
            new Kpi(BigDecimal.valueOf(now.units()), BigDecimal.valueOf(prev.units())),
            new Kpi(BigDecimal.valueOf(signups), BigDecimal.valueOf(prevSignups)),
            new Kpi(repeatRate(now.customers(), range), prev.customers().isEmpty() ? null : repeatRate(prev.customers(), prevRange)),
            DEFINITIONS
        );
    }

    @Transactional(readOnly = true)
    public Revenue revenue(Range range, ProductCategory category, String interval) {
        String unit = normalizeInterval(interval);
        Map<LocalDate, BigDecimal> revenue = new HashMap<>();
        Map<LocalDate, Set<String>> orders = new HashMap<>();
        for (Line l : lines(range, category)) {
            LocalDate bucket = bucket(l.day(), unit);
            revenue.merge(bucket, category == null ? BigDecimal.ZERO : l.lineTotal(), BigDecimal::add);
            if (orders.computeIfAbsent(bucket, k -> new HashSet<>()).add(l.orderId()) && category == null) {
                revenue.merge(bucket, l.orderTotal(), BigDecimal::add);
            }
        }
        List<RevenuePoint> points = buckets(range, unit).stream()
            .map(b -> new RevenuePoint(b, revenue.getOrDefault(b, BigDecimal.ZERO), orders.getOrDefault(b, Set.of()).size()))
            .toList();
        return new Revenue("INR", unit, points);
    }

    @Transactional(readOnly = true)
    public Products products(Range range, ProductCategory category) {
        record Acc(String name, ProductCategory category, long[] units, BigDecimal[] revenue) {
        }
        Map<String, Acc> byProduct = new LinkedHashMap<>();
        for (Line l : lines(range, category)) {
            Acc acc = byProduct.computeIfAbsent(l.productId(),
                k -> new Acc(l.productName(), l.category(), new long[1], new BigDecimal[]{BigDecimal.ZERO}));
            acc.units()[0] += l.quantity();
            acc.revenue()[0] = acc.revenue()[0].add(l.lineTotal());
        }
        BigDecimal total = byProduct.values().stream().map(a -> a.revenue()[0]).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<ProductRow> rows = byProduct.entrySet().stream()
            .map(e -> new ProductRow(e.getKey(), e.getValue().name(), e.getValue().category(), e.getValue().units()[0],
                e.getValue().revenue()[0],
                total.signum() == 0 ? BigDecimal.ZERO : e.getValue().revenue()[0].multiply(BigDecimal.valueOf(100)).divide(total, 1, RoundingMode.HALF_UP)))
            .sorted(Comparator.comparing(ProductRow::revenue).reversed())
            .limit(20)
            .toList();
        return new Products("INR", rows);
    }

    @Transactional(readOnly = true)
    public Customers customers(Range range, String interval) {
        String unit = normalizeInterval(interval);
        Map<LocalDate, Long> signups = signups(range).stream()
            .collect(Collectors.groupingBy(d -> bucket(d, unit), Collectors.counting()));
        Map<LocalDate, Set<Long>> paying = new HashMap<>();
        for (Line l : lines(range, null)) {
            paying.computeIfAbsent(bucket(l.day(), unit), k -> new HashSet<>()).add(l.userId());
        }
        List<CustomerPoint> points = buckets(range, unit).stream()
            .map(b -> new CustomerPoint(b, signups.getOrDefault(b, 0L), paying.getOrDefault(b, Set.of()).size()))
            .toList();
        return new Customers(unit, points);
    }

    private List<Line> lines(Range range, ProductCategory category) {
        return orderRepository.paidLinesBetween(range.startInstant(), range.endInstant()).stream()
            .map(r -> new Line((String) r[0], ((Instant) r[1]).atZone(StoreClock.ZONE).toLocalDate(), (BigDecimal) r[2],
                (Long) r[3], (String) r[4], (String) r[5], (ProductCategory) r[6], ((Number) r[7]).intValue(), (BigDecimal) r[8]))
            .filter(l -> category == null || l.category() == category)
            .toList();
    }

    private static Totals totals(List<Line> lines, ProductCategory category) {
        Map<String, BigDecimal> orderTotals = new HashMap<>();
        BigDecimal lineRevenue = BigDecimal.ZERO;
        long units = 0;
        Set<Long> customers = new HashSet<>();
        for (Line l : lines) {
            orderTotals.putIfAbsent(l.orderId(), l.orderTotal());
            lineRevenue = lineRevenue.add(l.lineTotal());
            units += l.quantity();
            customers.add(l.userId());
        }
        BigDecimal revenue = category == null
            ? orderTotals.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add)
            : lineRevenue;
        return new Totals(revenue, orderTotals.size(), units, customers);
    }

    private List<LocalDate> signups(Range range) {
        return userRepository.signupsBetween(Role.USER,
                range.from().atStartOfDay(StoreClock.ZONE).withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime(),
                range.to().plusDays(1).atStartOfDay(StoreClock.ZONE).withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime())
            .stream()
            .map(t -> t.atZone(ZoneId.systemDefault()).withZoneSameInstant(StoreClock.ZONE).toLocalDate())
            .toList();
    }

    /** Percentage (one decimal) of these customers with two or more paid orders up to the end of the range. */
    private BigDecimal repeatRate(Set<Long> customers, Range range) {
        if (customers.isEmpty()) {
            return BigDecimal.ZERO;
        }
        long repeat = orderRepository.paidOrderCounts(customers, range.endInstant()).stream()
            .filter(r -> ((Number) r[1]).longValue() >= 2).count();
        return BigDecimal.valueOf(repeat * 100L).divide(BigDecimal.valueOf(customers.size()), 1, RoundingMode.HALF_UP);
    }

    private static String normalizeInterval(String interval) {
        if (interval == null || interval.isBlank()) {
            return "day";
        }
        return switch (interval) {
            case "day", "week", "month" -> interval;
            default -> throw new IllegalArgumentException("Interval must be day, week or month.");
        };
    }

    private static LocalDate bucket(LocalDate day, String unit) {
        return switch (unit) {
            case "week" -> day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case "month" -> day.withDayOfMonth(1);
            default -> day;
        };
    }

    private static List<LocalDate> buckets(Range range, String unit) {
        List<LocalDate> out = new ArrayList<>();
        for (LocalDate d = bucket(range.from(), unit); !d.isAfter(range.to());
             d = switch (unit) {
                 case "week" -> d.plusWeeks(1);
                 case "month" -> d.plusMonths(1);
                 default -> d.plusDays(1);
             }) {
            out.add(d);
        }
        return out;
    }
}
