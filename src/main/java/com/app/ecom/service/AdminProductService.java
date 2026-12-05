package com.app.ecom.service;

import com.app.ecom.common.exception.ConflictException;
import com.app.ecom.common.exception.GlobalExceptionHandler;
import com.app.ecom.common.exception.RequestValidationException;
import com.app.ecom.common.exception.ResourceNotFoundException;
import com.app.ecom.common.response.Paginated;
import com.app.ecom.dto.admin.AdminProductResponse;
import com.app.ecom.dto.admin.AdminProductSummaryResponse;
import com.app.ecom.dto.admin.ProductInput;
import com.app.ecom.entity.Product;
import com.app.ecom.entity.ProductSpec;
import com.app.ecom.entity.User;
import com.app.ecom.enums.ProductCategory;
import com.app.ecom.enums.ProductStatus;
import com.app.ecom.repository.CartRepository;
import com.app.ecom.repository.ProductRepository;
import jakarta.persistence.criteria.Predicate;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.*;

/** Back-office product management: create, edit, publish/archive, delete drafts. */
@Service
@RequiredArgsConstructor
public class AdminProductService {

    private static final List<String> SORT_FIELDS = List.of("name", "price", "updatedAt", "stock", "unitsSold");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final ProductRepository productRepository;
    private final AuditService auditService;
    private final Validator validator;
    private final JsonMapper jsonMapper;
    private final ProductOrderHistory orderHistory;
    private final InventoryLocks inventoryLocks;
    private final CartRepository cartRepository;

    public record Filters(String q, ProductStatus status, ProductCategory category, String sort, int page, int pageSize) {
    }

    @Transactional(readOnly = true)
    public Paginated<AdminProductSummaryResponse> list(Filters f) {
        String[] parts = f.sort() == null ? new String[0] : f.sort().split(":");
        String field = parts.length > 0 && SORT_FIELDS.contains(parts[0]) ? parts[0] : "updatedAt";
        boolean asc = parts.length > 1 ? parts[1].equals("asc") : false;
        Sort sort = Sort.by(asc ? Sort.Direction.ASC : Sort.Direction.DESC, field).and(Sort.by("id"));
        int size = Math.min(100, Math.max(1, f.pageSize()));
        var page = productRepository.findAll(matching(f), PageRequest.of(Math.max(1, f.page()) - 1, size, sort));
        return Paginated.from(page, AdminProductSummaryResponse::from);
    }

    @Transactional(readOnly = true)
    public AdminProductResponse get(String id) {
        return AdminProductResponse.from(find(id));
    }

    @Transactional
    public AdminProductResponse create(ProductInput input, User actor) {
        checkRules(input, null);
        Product product = new Product();
        product.setId(uniqueId(input.name()));
        apply(product, input);
        // The id is assigned, so save() merges and returns a different instance; only that one has the timestamps.
        product = productRepository.save(product);
        auditService.record(actor, "product.create", "product", product.getId(), "Created " + product.getName());
        return AdminProductResponse.from(product);
    }

    /**
     * PATCH body is either {"status": "..."} (publish / archive / restore from the list page)
     * or the full set of writable fields (the edit form).
     */
    @Transactional
    public AdminProductResponse update(String id, Map<String, Object> body, User actor) {
        // Locked like checkout does, so an edit can't write back a stock level read before a reservation.
        Product product = findForUpdate(id);

        if (body.size() == 1 && body.containsKey("status")) {
            ProductStatus next = ProductStatus.fromValue(String.valueOf(body.get("status")));
            ProductStatus previous = product.getStatus();
            if (next != previous) {
                product.setStatus(next);
                auditService.record(actor, "product.status", "product", id, previous.value() + " → " + next.value());
            }
            return AdminProductResponse.from(product);
        }

        ProductInput input;
        try {
            input = jsonMapper.convertValue(body, ProductInput.class);
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException("Request body is missing or invalid.");
        }
        Set<ConstraintViolation<ProductInput>> violations = validator.validate(input);
        if (!violations.isEmpty()) {
            Map<String, String> errors = new LinkedHashMap<>();
            violations.forEach(v -> errors.putIfAbsent(
                GlobalExceptionHandler.toDottedPath(v.getPropertyPath().toString().replaceAll("<[^>]*>", "")),
                v.getMessage()));
            throw new RequestValidationException("Some product fields are invalid.", errors);
        }
        checkRules(input, id);
        apply(product, input);
        auditService.record(actor, "product.update", "product", id, "Updated " + product.getName());
        return AdminProductResponse.from(product);
    }

    /** Only drafts that were never ordered can be deleted; anything else is archived, to keep order history intact. */
    @Transactional
    public void delete(String id, User actor) {
        Product product = findForUpdate(id);
        if (product.getStatus() != ProductStatus.DRAFT || orderHistory.hasBeenOrdered(id)) {
            throw new ConflictException(
                "Only unpublished drafts that have never been ordered can be deleted. Archive this product instead.");
        }
        // It may still sit in carts from when it was published; those lines go with it.
        cartRepository.deleteLinesForProduct(id);
        productRepository.delete(product);
        auditService.record(actor, "product.delete", "product", id, "Deleted draft " + product.getName());
    }

    /** Rules that span fields, plus SKU uniqueness. */
    public void checkRules(ProductInput input, String existingId) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (input.compareAtPrice() != null && input.compareAtPrice() <= input.price()) {
            errors.put("compareAtPrice", "The original price must be higher than the selling price.");
        }
        Set<String> labels = new HashSet<>();
        for (int i = 0; i < input.specs().size(); i++) {
            if (!labels.add(input.specs().get(i).label().trim().toLowerCase())) {
                errors.put("specs." + i + ".label", "Spec names must be unique.");
            }
        }
        if (!errors.isEmpty()) {
            throw new RequestValidationException("Some product fields are invalid.", errors);
        }
        String sku = input.sku().trim();
        boolean taken = existingId == null
            ? productRepository.existsBySkuIgnoreCase(sku)
            : productRepository.existsBySkuIgnoreCaseAndIdNot(sku, existingId);
        if (taken) {
            throw new ConflictException("That SKU is already used by another product.", "sku_taken",
                Map.of("sku", "SKU already in use."));
        }
    }

    private static void apply(Product p, ProductInput in) {
        p.setName(in.name().trim());
        p.setSku(in.sku().trim().toUpperCase());
        p.setBrand(in.brand().trim());
        p.setCategory(in.category());
        p.setTint(in.category().tint());
        p.setIcon(in.icon());
        p.setImageUrl(in.imageUrl() == null || in.imageUrl().isBlank() ? null : in.imageUrl().trim());
        p.setStatus(in.status());
        p.setPrice(BigDecimal.valueOf(in.price()));
        p.setCompareAtPrice(in.compareAtPrice() == null ? null : BigDecimal.valueOf(in.compareAtPrice()));
        p.setStock(in.stock());
        p.setAvailability(in.availability());
        p.setWarrantyMonths(in.warrantyMonths());
        p.setShortDescription(in.shortDescription().trim());
        p.setDescription(in.description().trim());
        p.setCompatibility(in.compatibility().trim());
        p.getHighlights().clear();
        in.highlights().forEach(h -> p.getHighlights().add(h.trim()));
        p.getInTheBox().clear();
        in.inTheBox().forEach(h -> p.getInTheBox().add(h.trim()));
        p.getSpecs().clear();
        in.specs().forEach(s -> p.getSpecs().add(new ProductSpec(s.label().trim(), s.value().trim())));
    }

    private Product find(String id) {
        return productRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Product not found."));
    }

    private Product findForUpdate(String id) {
        Product product = inventoryLocks.lock(List.of(id)).get(id);
        if (product == null) {
            throw new ResourceNotFoundException("Product not found.");
        }
        return product;
    }

    private String uniqueId(String name) {
        String base = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        if (base.isEmpty()) {
            base = "product";
        }
        base = base.length() > 70 ? base.substring(0, 70) : base;
        String id = base;
        while (productRepository.existsById(id)) {
            id = base + "-" + (100 + RANDOM.nextInt(900));
        }
        return id;
    }

    private static Specification<Product> matching(Filters f) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (f.q() != null && !f.q().isBlank()) {
                String like = "%" + f.q().trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                    cb.like(cb.lower(root.get("name")), like),
                    cb.like(cb.lower(root.get("brand")), like),
                    cb.like(cb.lower(root.get("id")), like),
                    cb.like(cb.lower(root.get("sku")), like)
                ));
            }
            if (f.status() != null) {
                predicates.add(cb.equal(root.get("status"), f.status()));
            }
            if (f.category() != null) {
                predicates.add(cb.equal(root.get("category"), f.category()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
