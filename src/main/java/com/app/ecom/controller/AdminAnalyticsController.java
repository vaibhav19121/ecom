package com.app.ecom.controller;

import com.app.ecom.dto.admin.AnalyticsResponses.*;
import com.app.ecom.enums.ProductCategory;
import com.app.ecom.service.AnalyticsService;
import com.app.ecom.service.AnalyticsService.Range;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/** Aggregated analytics for admins and analysts. Dates are inclusive store-local days; default: the last 30 days. */
@Tag(name = "Admin – Analytics", description = "Revenue, orders, products and customers (ADMIN, ANALYST)")
@RestController
@RequestMapping("/api/admin/analytics")
@PreAuthorize("hasAnyRole('ADMIN', 'ANALYST')")
@RequiredArgsConstructor
public class AdminAnalyticsController {

    private final AnalyticsService analytics;

    @GetMapping("/overview")
    public Overview overview(@RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to,
                             @RequestParam(required = false) String category) {
        return analytics.overview(Range.of(from, to), category(category));
    }

    @GetMapping("/revenue")
    public Revenue revenue(@RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to,
                           @RequestParam(required = false) String category, @RequestParam(required = false) String interval) {
        return analytics.revenue(Range.of(from, to), category(category), interval);
    }

    @GetMapping("/products")
    public Products products(@RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to,
                             @RequestParam(required = false) String category) {
        return analytics.products(Range.of(from, to), category(category));
    }

    @GetMapping("/customers")
    public Customers customers(@RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to,
                               @RequestParam(required = false) String interval) {
        return analytics.customers(Range.of(from, to), interval);
    }

    private static ProductCategory category(String value) {
        return value == null || value.isBlank() ? null : ProductCategory.fromValue(value);
    }
}
