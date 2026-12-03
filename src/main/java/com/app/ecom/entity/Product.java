package com.app.ecom.entity;

import com.app.ecom.enums.ProductAvailability;
import com.app.ecom.enums.ProductCategory;
import com.app.ecom.enums.ProductStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
    name = "products",
    indexes = {
        @Index(name = "idx_products_status_category", columnList = "status, category"),
        @Index(name = "idx_products_status_brand", columnList = "status, brand")
    }
)
@Getter
@Setter
@NoArgsConstructor
public class Product {

    /** Human-readable slug used in URLs, e.g. "acc-aero-helmet". Assigned, not generated. */
    @Id
    @Column(length = 80)
    private String id;

    @Column(nullable = false, unique = true, length = 40)
    private String sku;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, length = 100)
    private String brand;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ProductCategory category;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    /** Original price before discount; null when the product isn't on sale. */
    @Column(precision = 12, scale = 2)
    private BigDecimal compareAtPrice;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Column(nullable = false)
    private double rating;

    @Column(nullable = false)
    private int reviewCount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ProductAvailability availability = ProductAvailability.IN_STOCK;

    @Column(nullable = false, length = 500)
    private String shortDescription;

    /** Free text describing which vehicles the part fits. */
    @Column(nullable = false)
    private String compatibility;

    /** Icon key the frontend renders instead of an image, e.g. "helmet". */
    @Column(nullable = false, length = 40)
    private String icon;

    /** Accent colour for the icon tile. */
    @Column(length = 20)
    private String tint;

    /** Photo URL or site path (/images/...). Null shows the icon illustration. */
    @Column(length = 500)
    private String imageUrl;

    /** Units available to sell. Admin-only; shoppers see {@link #effectiveAvailability()}. */
    @Column(columnDefinition = "integer default 0 not null")
    private int stock;

    @Column(columnDefinition = "TEXT")
    private String description;

    @ElementCollection
    @CollectionTable(name = "product_highlights", joinColumns = @JoinColumn(name = "product_id"))
    @OrderColumn(name = "position")
    @Column(name = "highlight", nullable = false)
    private List<String> highlights = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "product_specs", joinColumns = @JoinColumn(name = "product_id"))
    @OrderColumn(name = "position")
    private List<ProductSpec> specs = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "product_in_the_box", joinColumns = @JoinColumn(name = "product_id"))
    @OrderColumn(name = "position")
    @Column(name = "item", nullable = false)
    private List<String> inTheBox = new ArrayList<>();

    private Integer warrantyMonths;

    /** Drives the "popular" sort. Internal; not exposed in API responses. */
    @Column(nullable = false)
    private long unitsSold;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ProductStatus status = ProductStatus.DRAFT;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    /** "In stock" with no units left is really out of stock. */
    public ProductAvailability effectiveAvailability() {
        return availability == ProductAvailability.IN_STOCK && stock <= 0
            ? ProductAvailability.OUT_OF_STOCK
            : availability;
    }

    /** An offer only counts if the original price is actually higher. */
    public BigDecimal effectiveCompareAtPrice() {
        return compareAtPrice != null && compareAtPrice.compareTo(price) > 0 ? compareAtPrice : null;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
