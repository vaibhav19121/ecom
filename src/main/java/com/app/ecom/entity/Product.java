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
