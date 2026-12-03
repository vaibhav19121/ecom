package com.app.ecom.service;

import com.app.ecom.dto.cart.CartResponse.Pricing;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * The store's money rules, in one place: GST, shipping and promo codes. Amounts are whole
 * rupees. The cart and checkout both price through here, so they can never disagree.
 */
@Service
public class PricingService {

    public static final int GST_RATE_PERCENT = 18;
    public static final BigDecimal SHIPPING_FEE = BigDecimal.valueOf(149);
    public static final BigDecimal FREE_SHIPPING_FROM = BigDecimal.valueOf(5_000);
    public static final int MAX_LINE_QUANTITY = 10;

    public record Promo(String label, BigDecimal minSubtotal, Function<BigDecimal, BigDecimal> discount) {
    }

    private static final Map<String, Promo> PROMOS = Map.of(
        "VOLT500", new Promo("₹500 off orders over ₹5,000", BigDecimal.valueOf(5_000), subtotal -> BigDecimal.valueOf(500)),
        "GOELECTRIC", new Promo("10% off, up to ₹5,000", BigDecimal.valueOf(2_000),
            subtotal -> subtotal.multiply(BigDecimal.valueOf(10)).divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP)
                .min(BigDecimal.valueOf(5_000)))
    );

    public Optional<Promo> promo(String code) {
        return code == null ? Optional.empty() : Optional.ofNullable(PROMOS.get(code.trim().toUpperCase()));
    }

    /** The promo discount, or 0 when the code is unknown or the subtotal is under its minimum. */
    public BigDecimal discount(String promoCode, BigDecimal subtotal) {
        return promo(promoCode)
            .filter(p -> subtotal.compareTo(p.minSubtotal()) >= 0)
            .map(p -> p.discount().apply(subtotal))
            .orElse(BigDecimal.ZERO);
    }

    public Pricing price(BigDecimal subtotal, String promoCode) {
        BigDecimal discount = discount(promoCode, subtotal);
        BigDecimal taxable = subtotal.subtract(discount);
        BigDecimal tax = taxable.multiply(BigDecimal.valueOf(GST_RATE_PERCENT)).divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
        BigDecimal shipping = subtotal.signum() == 0 || subtotal.compareTo(FREE_SHIPPING_FROM) >= 0 ? BigDecimal.ZERO : SHIPPING_FEE;
        BigDecimal total = taxable.add(tax).add(shipping);
        return new Pricing("INR", whole(subtotal), whole(discount), whole(tax), GST_RATE_PERCENT, whole(shipping), whole(total));
    }

    public String minimumMessage(String code) {
        Promo promo = PROMOS.get(code);
        return code + " needs a cart subtotal of at least ₹" + String.format("%,d", promo.minSubtotal().intValue()) + ".";
    }

    private static BigDecimal whole(BigDecimal value) {
        return value.setScale(0, RoundingMode.HALF_UP);
    }
}
