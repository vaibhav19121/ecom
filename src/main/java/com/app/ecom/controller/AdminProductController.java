package com.app.ecom.controller;

import com.app.ecom.common.response.Paginated;
import com.app.ecom.dto.admin.AdminProductResponse;
import com.app.ecom.dto.admin.AdminProductSummaryResponse;
import com.app.ecom.dto.admin.ProductInput;
import com.app.ecom.entity.User;
import com.app.ecom.enums.ProductCategory;
import com.app.ecom.enums.ProductStatus;
import com.app.ecom.service.AdminProductService;
import com.app.ecom.service.ProductImageService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

import java.util.Map;

@Tag(name = "Admin – Products", description = "Catalogue management (ADMIN only)")
@RestController
@RequestMapping("/api/admin/products")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminProductController {

    private final AdminProductService service;
    private final ProductImageService images;

    public record ImageUploadResponse(String url) {}

    /** Examples: ?q=charger&status=draft, ?category=batteries&sort=stock:asc */
    @GetMapping
    public ResponseEntity<Paginated<AdminProductSummaryResponse>> list(
        @RequestParam(required = false) String q,
        @RequestParam(required = false) String status,
        @RequestParam(required = false) String category,
        @RequestParam(required = false) String sort,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "10") int pageSize
    ) {
        var filters = new AdminProductService.Filters(
            q,
            status == null || status.isBlank() ? null : ProductStatus.fromValue(status),
            category == null || category.isBlank() ? null : ProductCategory.fromValue(category),
            sort, page, pageSize
        );
        return ResponseEntity.ok(service.list(filters));
    }

    @GetMapping("/{productId}")
    public ResponseEntity<AdminProductResponse> get(@PathVariable String productId) {
        return ResponseEntity.ok(service.get(productId));
    }

    @PostMapping
    public ResponseEntity<AdminProductResponse> create(
        @Valid @RequestBody ProductInput input,
        @AuthenticationPrincipal User admin
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(input, admin));
    }

    /** Either {"status": "published"} or the full product (see {@link ProductInput}). */
    @PatchMapping("/{productId}")
    public ResponseEntity<AdminProductResponse> update(
        @PathVariable String productId,
        @RequestBody Map<String, Object> body,
        @AuthenticationPrincipal User admin
    ) {
        return ResponseEntity.ok(service.update(productId, body, admin));
    }

    /**
     * Uploads a product photo (JPEG, PNG or WebP, up to 5 MB) and returns its public URL.
     * The URL then goes into the product's imageUrl when the product is saved.
     */
    @PostMapping(path = "/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImageUploadResponse> uploadImage(@RequestParam("file") MultipartFile file) throws IOException {
        return ResponseEntity.status(HttpStatus.CREATED).body(new ImageUploadResponse(images.upload(file)));
    }

    @DeleteMapping("/{productId}")
    public ResponseEntity<Void> delete(@PathVariable String productId, @AuthenticationPrincipal User admin) {
        service.delete(productId, admin);
        return ResponseEntity.noContent().build();
    }
}
