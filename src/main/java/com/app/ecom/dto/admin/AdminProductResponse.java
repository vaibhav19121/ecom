package com.app.ecom.dto.admin;

import com.app.ecom.dto.product.ProductDetailResponse.Spec;
import com.app.ecom.entity.Product;
import com.app.ecom.enums.ProductAvailability;
import com.app.ecom.enums.ProductCategory;
import com.app.ecom.enums.ProductStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Full product record for the admin form. Shows the stored availability and offer price
 * (what the admin entered), not the storefront's derived values.
 */
public record AdminProductResponse(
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
    Integer warrantyMonths,
    ProductStatus status,
    int stock,
    long unitsSold,
    Instant updatedAt
) {

    public static AdminProductResponse from(Product p) {
        return new AdminProductResponse(
            p.getId(), p.getSku(), p.getName(), p.getBrand(), p.getCategory(), p.getPrice(), p.getCompareAtPrice(),
            p.getCurrency(), p.getRating(), p.getReviewCount(), p.getAvailability(), p.getShortDescription(),
            p.getCompatibility(), p.getIcon(), p.getTint(), p.getImageUrl(), p.getCreatedAt(), p.getDescription(),
            List.copyOf(p.getHighlights()),
            p.getSpecs().stream().map(s -> new Spec(s.getLabel(), s.getValue())).toList(),
            List.copyOf(p.getInTheBox()),
            p.getWarrantyMonths(), p.getStatus(), p.getStock(), p.getUnitsSold(), p.getUpdatedAt()
        );
    }
}
