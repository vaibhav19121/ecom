package com.app.ecom.dto.product;

import com.app.ecom.enums.ProductCategory;
import com.app.ecom.enums.ProductSort;

import java.util.Arrays;
import java.util.List;

/** Parsed, validated query parameters of GET /api/products. */
public record ProductSearchCriteria(
    ProductCategory category,
    String brand,
    String query,
    boolean onSale,
    String excludeId,
    List<String> ids,
    ProductSort sort,
    int page,
    int pageSize
) {

    public static final int DEFAULT_PAGE_SIZE = 12;
    public static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_IDS = 100;

    /** Builds criteria from raw request params; throws IllegalArgumentException on bad input (→ 400). */
    public static ProductSearchCriteria from(
        String category,
        String brand,
        String q,
        boolean onSale,
        String excludeId,
        String ids,
        String sort,
        Integer page,
        Integer pageSize
    ) {
        List<String> idList = blankToNull(ids) == null
            ? List.of()
            : Arrays.stream(ids.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();

        if (idList.size() > MAX_IDS) {
            throw new IllegalArgumentException("At most " + MAX_IDS + " ids can be requested at once");
        }

        int size = pageSize == null ? DEFAULT_PAGE_SIZE : Math.min(MAX_PAGE_SIZE, Math.max(1, pageSize));
        int pageNumber = page == null ? 1 : Math.max(1, page);

        return new ProductSearchCriteria(
            blankToNull(category) == null ? null : ProductCategory.fromValue(category.trim()),
            blankToNull(brand),
            blankToNull(q),
            onSale,
            blankToNull(excludeId),
            idList,
            ProductSort.fromValue(sort),
            pageNumber,
            size
        );
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
