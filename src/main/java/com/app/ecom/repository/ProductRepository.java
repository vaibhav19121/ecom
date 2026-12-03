package com.app.ecom.repository;

import com.app.ecom.entity.Product;
import com.app.ecom.enums.ProductStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductRepository
    extends JpaRepository<Product, String>, JpaSpecificationExecutor<Product> {

    Optional<Product> findByIdAndStatus(String id, ProductStatus status);

    boolean existsBySkuIgnoreCase(String sku);

    boolean existsBySkuIgnoreCaseAndIdNot(String sku, String id);

    /** Row lock, for changing stock when an order is placed. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Product p WHERE p.id IN :ids ORDER BY p.id")
    List<Product> findAllByIdForUpdate(@Param("ids") java.util.Collection<String> ids);

    /** Rows of [ProductCategory, Long count]. */
    @Query("SELECT p.category, COUNT(p) FROM Product p WHERE p.status = :status GROUP BY p.category")
    List<Object[]> countByCategory(@Param("status") ProductStatus status);

    /** Rows of [String brand, Long count], most products first. */
    @Query("""
        SELECT p.brand, COUNT(p) FROM Product p
        WHERE p.status = :status
        GROUP BY p.brand
        ORDER BY COUNT(p) DESC, p.brand ASC
        """)
    List<Object[]> countByBrand(@Param("status") ProductStatus status);
}
