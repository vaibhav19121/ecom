package com.app.ecom.service;

import com.app.ecom.common.exception.ConflictException;
import com.app.ecom.common.exception.RequestValidationException;
import com.app.ecom.common.exception.ResourceNotFoundException;
import com.app.ecom.dto.cart.CartResponse;
import com.app.ecom.entity.Cart;
import com.app.ecom.entity.CartLine;
import com.app.ecom.entity.Order;
import com.app.ecom.entity.Product;
import com.app.ecom.entity.User;
import com.app.ecom.enums.ProductAvailability;
import com.app.ecom.enums.ProductStatus;
import com.app.ecom.repository.CartRepository;
import com.app.ecom.repository.ProductRepository;
import com.app.ecom.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** The signed-in user's cart. Every response is re-priced from the live catalogue. */
@Service
@RequiredArgsConstructor
public class CartService {

    private final CartRepository cartRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final PricingService pricing;

    @Transactional
    public CartResponse get(User user) {
        return view(cartFor(user));
    }

    @Transactional
    public CartResponse add(User user, String productId, int quantity) {
        Cart cart = cartFor(user);
        Product product = productRepository.findByIdAndStatus(productId, ProductStatus.PUBLISHED)
            .orElseThrow(() -> new IllegalArgumentException("That product is not available."));
        if (product.effectiveAvailability() == ProductAvailability.OUT_OF_STOCK) {
            throw new ConflictException(product.getName() + " is out of stock.", "out_of_stock");
        }
        CartLine existing = cart.getLines().stream()
            .filter(l -> l.getProduct().getId().equals(productId)).findFirst().orElse(null);
        int total = (existing == null ? 0 : existing.getQuantity()) + Math.max(1, quantity);
        if (total > PricingService.MAX_LINE_QUANTITY) {
            throw new IllegalArgumentException("You can order up to " + PricingService.MAX_LINE_QUANTITY + " of this item.");
        }
        if (existing == null) {
            cart.getLines().add(new CartLine(cart, product, total));
        } else {
            existing.setQuantity(total);
        }
        cartRepository.saveAndFlush(cart);
        return view(cart);
    }

    @Transactional
    public CartResponse updateQuantity(User user, Long lineId, int quantity) {
        Cart cart = cartFor(user);
        line(cart, lineId).setQuantity(quantity);
        return view(cart);
    }

    @Transactional
    public CartResponse remove(User user, Long lineId) {
        Cart cart = cartFor(user);
        cart.getLines().removeIf(l -> l.getId().equals(lineId));
        if (cart.getLines().isEmpty()) {
            cart.setPromoCode(null);
        }
        return view(cart);
    }

    @Transactional
    public CartResponse applyPromo(User user, String rawCode) {
        String code = rawCode.trim().toUpperCase();
        PricingService.Promo promo = pricing.promo(code).orElseThrow(() -> new RequestValidationException(
            "That promo code is invalid or has expired.", Map.of("code", "Invalid promo code.")));
        Cart cart = cartFor(user);
        if (cart.getLines().isEmpty()) {
            throw new IllegalArgumentException("Add an item before applying a promo code.");
        }
        if (subtotal(cart).compareTo(promo.minSubtotal()) < 0) {
            throw new RequestValidationException(pricing.minimumMessage(code),
                Map.of("code", "Cart subtotal is below this code’s minimum."));
        }
        cart.setPromoCode(code);
        return view(cart);
    }

    @Transactional
    public CartResponse removePromo(User user) {
        Cart cart = cartFor(user);
        cart.setPromoCode(null);
        return view(cart);
    }

    /**
     * After payment, which can come long after checkout: takes out only what the paid order bought,
     * so items added or increased while payment was pending stay in the cart.
     */
    @Transactional
    public void removeOrdered(Order order) {
        Cart cart = cartFor(order.getUser());
        Map<String, Integer> bought = new HashMap<>();
        order.getLines().forEach(l -> bought.merge(l.getProduct().getId(), l.getQuantity(), Integer::sum));
        for (Iterator<CartLine> it = cart.getLines().iterator(); it.hasNext(); ) {
            CartLine line = it.next();
            int left = line.getQuantity() - bought.getOrDefault(line.getProduct().getId(), 0);
            if (left <= 0) {
                it.remove();
            } else {
                line.setQuantity(left);
            }
        }
        if (cart.getLines().isEmpty() || Objects.equals(cart.getPromoCode(), order.getPromoCode())) {
            cart.setPromoCode(null);
        }
    }

    /**
     * The user's cart (lines joined to live products), created on first use. Every cart operation
     * goes through here and first locks the user's row, so concurrent requests for one user run one
     * at a time: two first requests can't both insert a cart, and two adds can't lose a quantity.
     */
    @Transactional
    public Cart cartFor(User user) {
        userRepository.findByIdForUpdate(user.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Account not found."));
        return cartRepository.findByUser(user).orElseGet(() ->
            cartRepository.save(new Cart(userRepository.getReferenceById(user.getId()))));
    }

    /** Prices the cart. Lines whose product was unpublished are dropped, with a warning. */
    public CartResponse view(Cart cart) {
        List<String> warnings = new ArrayList<>();
        List<CartResponse.Line> items = new ArrayList<>();

        for (Iterator<CartLine> it = cart.getLines().iterator(); it.hasNext(); ) {
            CartLine line = it.next();
            Product p = line.getProduct();
            if (p.getStatus() != ProductStatus.PUBLISHED) {
                it.remove();
                warnings.add("An item in your cart is no longer sold and was removed.");
                continue;
            }
            ProductAvailability availability = p.effectiveAvailability();
            if (availability == ProductAvailability.OUT_OF_STOCK) {
                warnings.add(p.getName() + " is out of stock. Remove it to continue to checkout.");
            }
            BigDecimal unit = p.getPrice();
            items.add(new CartResponse.Line(
                String.valueOf(line.getId()), p.getId(), p.getSku(), p.getName(), p.getBrand(), p.getCategory(),
                p.getIcon(), p.getTint(), p.getImageUrl(), line.getQuantity(), unit,
                unit.multiply(BigDecimal.valueOf(line.getQuantity())), availability
            ));
        }
        if (items.isEmpty()) {
            cart.setPromoCode(null);
        }

        BigDecimal subtotal = items.stream().map(CartResponse.Line::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        CartResponse.Pricing priced = pricing.price(subtotal, cart.getPromoCode());
        if (cart.getPromoCode() != null && pricing.promo(cart.getPromoCode()).isPresent()
            && priced.discount().signum() == 0 && !items.isEmpty()) {
            warnings.add(pricing.minimumMessage(cart.getPromoCode()) + " It will apply once your cart reaches that amount.");
        }

        int count = items.stream().mapToInt(CartResponse.Line::quantity).sum();
        return new CartResponse(items, count, cart.getPromoCode(), priced, warnings, version(items, priced));
    }

    private static BigDecimal subtotal(Cart cart) {
        return cart.getLines().stream()
            .filter(l -> l.getProduct().getStatus() == ProductStatus.PUBLISHED)
            .map(l -> l.getProduct().getPrice().multiply(BigDecimal.valueOf(l.getQuantity())))
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static CartLine line(Cart cart, Long lineId) {
        return cart.getLines().stream().filter(l -> l.getId().equals(lineId)).findFirst()
            .orElseThrow(() -> new ResourceNotFoundException("That item is no longer in your cart."));
    }

    /** Changes whenever contents or prices change; checkout sends it back to detect a stale cart. */
    private static String version(List<CartResponse.Line> items, CartResponse.Pricing priced) {
        StringBuilder sb = new StringBuilder();
        items.forEach(i -> sb.append(i.id()).append(':').append(i.quantity()).append(':').append(i.unitPrice().toPlainString()).append(';'));
        sb.append(priced.total().toPlainString());
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(sb.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest, 0, 8);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
