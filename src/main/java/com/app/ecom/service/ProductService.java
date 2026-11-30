package com.app.ecom.service;

import com.app.ecom.common.exception.ResourceNotFoundException;
import com.app.ecom.dto.product.ProductDetailResponse;
import com.app.ecom.dto.product.ProductListResponse;
import com.app.ecom.dto.product.ProductListResponse.FacetCount;
import com.app.ecom.dto.product.ProductListResponse.Facets;
import com.app.ecom.dto.product.ProductSearchCriteria;
import com.app.ecom.dto.product.ProductSummaryResponse;
import com.app.ecom.entity.Product;
import com.app.ecom.enums.ProductCategory;
import com.app.ecom.enums.ProductStatus;
import com.app.ecom.repository.ProductRepository;
import com.app.ecom.repository.ProductSpecifications;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductService {

    private final ProductRepository productRepository;

    public ProductListResponse search(ProductSearchCriteria criteria) {

        PageRequest pageRequest = PageRequest.of(
            criteria.page() - 1,
            criteria.pageSize(),
            criteria.sort().toSort()
        );

        Page<Product> page = productRepository.findAll(
            ProductSpecifications.matching(criteria),
            pageRequest
        );

        return new ProductListResponse(
            page.getContent().stream().map(ProductSummaryResponse::from).toList(),
            criteria.page(),
            criteria.pageSize(),
            page.getTotalElements(),
            facets()
        );
    }

    public ProductDetailResponse getPublished(String id) {
        Product product = productRepository.findByIdAndStatus(id, ProductStatus.PUBLISHED)
            .orElseThrow(() -> new ResourceNotFoundException("That product isn’t available."));
        return ProductDetailResponse.from(product);
    }

    private Facets facets() {
        Map<ProductCategory, Long> categoryCounts = new EnumMap<>(ProductCategory.class);
        for (Object[] row : productRepository.countByCategory(ProductStatus.PUBLISHED)) {
            categoryCounts.put((ProductCategory) row[0], (Long) row[1]);
        }

        // Every category is listed, in a fixed order, even when it has no products yet.
        List<FacetCount> categories = Arrays.stream(ProductCategory.values())
            .map(c -> new FacetCount(c.value(), categoryCounts.getOrDefault(c, 0L)))
            .toList();

        List<FacetCount> brands = productRepository.countByBrand(ProductStatus.PUBLISHED).stream()
            .map(row -> new FacetCount((String) row[0], (Long) row[1]))
            .toList();

        return new Facets(categories, brands);
    }
}
