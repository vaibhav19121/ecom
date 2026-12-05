package com.app.ecom.dto.product;

import com.app.ecom.entity.Product;
import com.app.ecom.enums.ProductAvailability;
import com.app.ecom.enums.ProductCategory;

import java.math.BigDecimal;
import java.time.Instant;

/** A product as shown on cards and in lists (no long-form detail fields). */
public record ProductSummaryResponse(
    String id,
    String sku,
    String name,
    String brand,
    ProductCategory category,
    BigDecimal price,
    BigDecimal compareAtPrice,
    String currency,
    double rating,
    int reviewCount,
    ProductAvailability availability,
    String shortDescription,
    String compatibility,
    String icon,
    String tint,
    String imageUrl,
    Instant createdAt
) {

    public static ProductSummaryResponse from(Product p) {
        return new ProductSummaryResponse(
            p.getId(),
            p.getSku(),
            p.getName(),
            p.getBrand(),
            p.getCategory(),
            p.getPrice(),
            p.effectiveCompareAtPrice(),
            p.getCurrency(),
            p.getRating(),
            p.getReviewCount(),
            p.effectiveAvailability(),
            p.getShortDescription(),
            p.getCompatibility(),
            p.getIcon(),
            p.getTint(),
            p.getImageUrl(),
            p.getCreatedAt()
        );
    }
}
