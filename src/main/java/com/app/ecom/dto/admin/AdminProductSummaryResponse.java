package com.app.ecom.dto.admin;

import com.app.ecom.entity.Product;
import com.app.ecom.enums.ProductAvailability;
import com.app.ecom.enums.ProductCategory;
import com.app.ecom.enums.ProductStatus;

import java.math.BigDecimal;
import java.time.Instant;

/** A row of the admin products table. Availability is the effective one (in stock with 0 units = out of stock). */
public record AdminProductSummaryResponse(
    String id,
    String sku,
    String name,
    String brand,
    ProductCategory category,
    String icon,
    String tint,
    String imageUrl,
    ProductStatus status,
    BigDecimal price,
    String currency,
    ProductAvailability availability,
    int stock,
    long unitsSold,
    Instant updatedAt
) {

    public static AdminProductSummaryResponse from(Product p) {
        return new AdminProductSummaryResponse(
            p.getId(), p.getSku(), p.getName(), p.getBrand(), p.getCategory(), p.getIcon(), p.getTint(),
            p.getImageUrl(), p.getStatus(), p.getPrice(), p.getCurrency(), p.effectiveAvailability(),
            p.getStock(), p.getUnitsSold(), p.getUpdatedAt()
        );
    }
}
