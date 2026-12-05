package com.app.ecom.controller;

import com.app.ecom.dto.cart.AddToCartRequest;
import com.app.ecom.dto.cart.ApplyPromoRequest;
import com.app.ecom.dto.cart.CartResponse;
import com.app.ecom.dto.cart.UpdateCartLineRequest;
import com.app.ecom.entity.User;
import com.app.ecom.service.CartService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Cart", description = "The signed-in user's cart, priced by the server")
@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    @GetMapping
    public CartResponse get(@AuthenticationPrincipal User user) {
        return cartService.get(user);
    }

    @PostMapping("/items")
    public CartResponse add(@AuthenticationPrincipal User user, @Valid @RequestBody AddToCartRequest request) {
        return cartService.add(user, request.productId(), request.quantity() == null ? 1 : request.quantity());
    }

    @PatchMapping("/items/{lineId}")
    public CartResponse update(
        @AuthenticationPrincipal User user,
        @PathVariable Long lineId,
        @Valid @RequestBody UpdateCartLineRequest request
    ) {
        return cartService.updateQuantity(user, lineId, request.quantity());
    }

    @DeleteMapping("/items/{lineId}")
    public CartResponse remove(@AuthenticationPrincipal User user, @PathVariable Long lineId) {
        return cartService.remove(user, lineId);
    }

    @PutMapping("/promo")
    public CartResponse applyPromo(@AuthenticationPrincipal User user, @Valid @RequestBody ApplyPromoRequest request) {
        return cartService.applyPromo(user, request.code());
    }

    @DeleteMapping("/promo")
    public CartResponse removePromo(@AuthenticationPrincipal User user) {
        return cartService.removePromo(user);
    }
}
