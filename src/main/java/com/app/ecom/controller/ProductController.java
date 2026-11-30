package com.app.ecom.controller;

import com.app.ecom.dto.product.ProductDetailResponse;
import com.app.ecom.dto.product.ProductListResponse;
import com.app.ecom.dto.product.ProductSearchCriteria;
import com.app.ecom.service.ProductService;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Public storefront catalogue. No authentication required. */
@Tag(name = "Products", description = "Public storefront catalogue")
@SecurityRequirements
@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    /**
     * Lists published products.
     * Examples: ?sort=popular&pageSize=8, ?category=chargers, ?onSale=true&sort=price_asc, ?q=helmet
     */
    @GetMapping
    public ResponseEntity<ProductListResponse> list(
        @RequestParam(required = false) String category,
        @RequestParam(required = false) String brand,
        @RequestParam(required = false) String q,
        @RequestParam(defaultValue = "false") boolean onSale,
        @RequestParam(required = false) String excludeId,
        @RequestParam(required = false) String ids,
        @RequestParam(required = false) String sort,
        @RequestParam(required = false) Integer page,
        @RequestParam(required = false) Integer pageSize
    ) {
        ProductSearchCriteria criteria = ProductSearchCriteria.from(
            category, brand, q, onSale, excludeId, ids, sort, page, pageSize
        );
        return ResponseEntity.ok(productService.search(criteria));
    }

    @GetMapping("/{productId}")
    public ResponseEntity<ProductDetailResponse> get(@PathVariable String productId) {
        return ResponseEntity.ok(productService.getPublished(productId));
    }
}
