package com.app.ecom.dto.product;

import java.util.List;

/**
 * Response of GET /api/products. {@code page} is 1-based.
 * Facets count the whole published catalogue (not just the filtered results),
 * so the storefront can show category and brand totals.
 */
public record ProductListResponse(
    List<ProductSummaryResponse> items,
    int page,
    int pageSize,
    long total,
    Facets facets
) {

    public record Facets(List<FacetCount> categories, List<FacetCount> brands) {
    }

    public record FacetCount(String value, long count) {
    }
}
