package com.app.ecom.service;

import com.app.ecom.entity.Product;
import com.app.ecom.repository.ProductRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The one locking protocol for anything that reads and writes product rows (stock, units sold,
 * edits): row locks taken in id order, so two transactions never deadlock on each other.
 *
 * <p>A locking query does not refresh entities this transaction has already loaded (checkout, for
 * one, prices the cart first), so each locked product is re-read. Without that, two checkouts
 * could both see the last unit in stock and both reserve it.
 */
@Component
public class InventoryLocks {

    private final ProductRepository productRepository;

    @PersistenceContext
    private EntityManager entityManager;

    public InventoryLocks(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    /** Locks and reloads the products; ids that don't exist are simply absent from the result. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Map<String, Product> lock(Collection<String> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        var products = productRepository.findAllByIdForUpdate(new TreeSet<>(ids));
        products.forEach(entityManager::refresh);
        return products.stream().collect(Collectors.toMap(Product::getId, Function.identity()));
    }
}
