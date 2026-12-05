package com.app.ecom.repository;

import com.app.ecom.entity.Cart;
import com.app.ecom.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CartRepository extends JpaRepository<Cart, Long> {

    Optional<Cart> findByUser(User user);

    /** Removes the product from every cart (before deleting a draft that was once published). */
    @Modifying
    @Query("DELETE FROM CartLine l WHERE l.product.id = :productId")
    int deleteLinesForProduct(@Param("productId") String productId);
}
