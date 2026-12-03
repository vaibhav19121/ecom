package com.app.ecom.dto.cart;

import com.app.ecom.enums.ProductAvailability;
import com.app.ecom.enums.ProductCategory;

import java.math.BigDecimal;
import java.util.List;

/** The cart as the storefront shows it. All money is computed here; the client never adds it up. */
public record CartResponse(
    List<Line> items,
    int itemCount,
    String promoCode,
    Pricing pricing,
    List<String> warnings,
    String version
) {

    public record Line(
        String id,
        String productId,
        String sku,
        String productName,
        String brand,
        ProductCategory category,
        String icon,
        String tint,
        String imageUrl,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal,
        ProductAvailability availability
    ) {
    }

    public record Pricing(
        String currency,
        BigDecimal subtotal,
        BigDecimal discount,
        BigDecimal tax,
        int taxRatePercent,
        BigDecimal shipping,
        BigDecimal total
    ) {
    }
}
