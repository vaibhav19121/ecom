package com.app.ecom.repository;

import com.app.ecom.dto.product.ProductSearchCriteria;
import com.app.ecom.entity.Product;
import com.app.ecom.enums.ProductStatus;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Builds the WHERE clause for the storefront product list. */
public final class ProductSpecifications {

    private static final char LIKE_ESCAPE = '\\';

    private ProductSpecifications() {
    }

    public static Specification<Product> matching(ProductSearchCriteria criteria) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            predicates.add(cb.equal(root.get("status"), ProductStatus.PUBLISHED));

            if (criteria.category() != null) {
                predicates.add(cb.equal(root.get("category"), criteria.category()));
            }
            if (criteria.brand() != null) {
                predicates.add(cb.equal(cb.lower(root.get("brand")), criteria.brand().toLowerCase(Locale.ROOT)));
            }
            if (criteria.onSale()) {
                predicates.add(cb.isNotNull(root.get("compareAtPrice")));
                predicates.add(cb.greaterThan(root.get("compareAtPrice"), root.get("price")));
            }
            if (criteria.excludeId() != null) {
                predicates.add(cb.notEqual(root.get("id"), criteria.excludeId()));
            }
            if (!criteria.ids().isEmpty()) {
                predicates.add(root.get("id").in(criteria.ids()));
            }
            if (criteria.query() != null) {
                String pattern = "%" + escapeLike(criteria.query().toLowerCase(Locale.ROOT)) + "%";
                predicates.add(cb.or(
                    containsIgnoreCase(cb, root.get("name"), pattern),
                    containsIgnoreCase(cb, root.get("brand"), pattern),
                    containsIgnoreCase(cb, root.get("sku"), pattern),
                    containsIgnoreCase(cb, root.get("shortDescription"), pattern),
                    containsIgnoreCase(cb, root.get("compatibility"), pattern)
                ));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static Predicate containsIgnoreCase(CriteriaBuilder cb, Expression<String> field, String pattern) {
        return cb.like(cb.lower(field), pattern, LIKE_ESCAPE);
    }

    /** Treat % and _ in user input literally. */
    private static String escapeLike(String input) {
        return input
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_");
    }
}
