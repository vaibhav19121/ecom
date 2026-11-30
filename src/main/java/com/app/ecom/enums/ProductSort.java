package com.app.ecom.enums;

import org.springframework.data.domain.Sort;

import java.util.Arrays;

/** Sort options accepted by GET /api/products?sort=... */
public enum ProductSort {
    POPULAR("popular", Sort.by(Sort.Order.desc("unitsSold"))),
    PRICE_ASC("price_asc", Sort.by(Sort.Order.asc("price"))),
    PRICE_DESC("price_desc", Sort.by(Sort.Order.desc("price"))),
    TOP_RATED("top_rated", Sort.by(Sort.Order.desc("rating"), Sort.Order.desc("reviewCount"))),
    NEWEST("newest", Sort.by(Sort.Order.desc("createdAt")));

    private final String value;
    private final Sort sort;

    ProductSort(String value, Sort sort) {
        this.value = value;
        this.sort = sort;
    }

    /** The sort plus a stable tiebreaker, so pages never repeat or skip items. */
    public Sort toSort() {
        return sort.and(Sort.by(Sort.Order.asc("id")));
    }

    public static ProductSort fromValue(String value) {
        if (value == null || value.isBlank()) {
            return POPULAR;
        }
        return Arrays.stream(values())
            .filter(s -> s.value.equalsIgnoreCase(value))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Unknown sort: " + value));
    }
}
