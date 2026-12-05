package com.app.ecom.dto.admin;

import com.app.ecom.enums.ProductAvailability;
import com.app.ecom.enums.ProductCategory;
import com.app.ecom.enums.ProductStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.util.List;

/**
 * Writable product fields. Same rules as the storefront's product-admin.schema.ts.
 * Ratings, sales and the illustration tint are computed by the server.
 */
public record ProductInput(
    @NotBlank(message = "Enter a product name.") @Size(min = 2, max = 80, message = "Use 2–80 characters.")
    String name,

    @NotNull(message = "Use 4–20 letters, numbers or dashes.")
    @Pattern(regexp = "^\\s*[A-Za-z0-9-]{4,20}\\s*$", message = "Use 4–20 letters, numbers or dashes.")
    String sku,

    @NotBlank(message = "Enter a brand.") @Size(min = 2, max = 40, message = "Use 2–40 characters.")
    String brand,

    @NotNull(message = "Choose a category.")
    ProductCategory category,

    @NotNull(message = "Choose an illustration.")
    @Pattern(regexp = ICONS, message = "Choose an illustration.")
    String icon,

    @Size(max = 500)
    @Pattern(regexp = "^$|^(https?://|/)\\S+$", message = "Use a full https:// URL or a path starting with /.")
    String imageUrl,

    @NotNull(message = "Choose a status.")
    ProductStatus status,

    @NotNull(message = "Enter a price.") @Min(value = 1, message = "Must be at least 1.")
    Integer price,

    @Min(value = 0, message = "Must be at least 0.")
    Integer compareAtPrice,

    @NotNull(message = "Enter stock.") @Min(value = 0, message = "Must be at least 0.")
    Integer stock,

    @NotNull(message = "Choose availability.")
    ProductAvailability availability,

    @NotNull(message = "Enter the warranty.")
    @Min(value = 0, message = "Must be at least 0.") @Max(value = 120, message = "Must be at most 120.")
    Integer warrantyMonths,

    @NotBlank(message = "Write a short description (10+ characters).")
    @Size(min = 10, max = 160, message = "Write a short description (10+ characters).")
    String shortDescription,

    @NotBlank(message = "Write a description (30+ characters).")
    @Size(min = 30, max = 1500, message = "Write a description (30+ characters).")
    String description,

    @NotBlank(message = "Say what this fits.")
    @Size(min = 3, max = 120, message = "Say what this fits.")
    String compatibility,

    @NotNull @Size(min = 1, max = 6, message = "Add 1–6 highlights.")
    List<@NotBlank @Size(max = 120) String> highlights,

    @NotNull @Size(min = 1, max = 10, message = "List 1–10 items in the box.")
    List<@NotBlank @Size(max = 120) String> inTheBox,

    @NotNull @Size(max = 12, message = "Up to 12 specs.")
    List<@NotNull(message = "Remove the empty spec.") @Valid Spec> specs
) {

    public static final String ICONS = "^(helmet|cover|mat|seat|phone|lock|light|cleaning|battery|battery-pack|charger"
        + "|cable|adapter|station|brake|tyre|wiper|controller|motor|part)$";

    public record Spec(
        @NotBlank(message = "Name the spec.") @Size(max = 40) String label,
        @NotBlank(message = "Enter a value.") @Size(max = 80) String value
    ) {
    }
}
