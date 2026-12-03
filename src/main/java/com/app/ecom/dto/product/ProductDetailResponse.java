package com.app.ecom.dto.product;

import com.app.ecom.entity.Product;
import com.app.ecom.enums.ProductAvailability;
import com.app.ecom.enums.ProductCategory;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Full product for the product details page. */
public record ProductDetailResponse(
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
    Instant createdAt,
    String description,
    List<String> highlights,
    List<Spec> specs,
    List<String> inTheBox,
    Integer warrantyMonths
) {

    public record Spec(String label, String value) {
    }

    public static ProductDetailResponse from(Product p) {
        return new ProductDetailResponse(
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
            p.getCreatedAt(),
            p.getDescription(),
            List.copyOf(p.getHighlights()),
            p.getSpecs().stream().map(s -> new Spec(s.getLabel(), s.getValue())).toList(),
            List.copyOf(p.getInTheBox()),
            p.getWarrantyMonths()
        );
    }
}
