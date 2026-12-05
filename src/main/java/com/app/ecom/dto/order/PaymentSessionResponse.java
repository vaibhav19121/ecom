package com.app.ecom.dto.order;

import java.math.BigDecimal;

/** Hand-off to the payment provider. The order is not confirmed until the provider says so. */
public record PaymentSessionResponse(String sessionId, BigDecimal amount, String currency) {
}
