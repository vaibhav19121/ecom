package com.app.ecom.chat;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Formats rupees the Indian way: ₹1,49,999. */
final class Money {

    private Money() {
    }

    static String inr(BigDecimal amount) {
        String digits = amount.setScale(0, RoundingMode.HALF_UP).abs().toPlainString();
        StringBuilder out = new StringBuilder();
        int len = digits.length();
        if (len <= 3) {
            out.append(digits);
        } else {
            String head = digits.substring(0, len - 3);
            String tail = digits.substring(len - 3);
            StringBuilder grouped = new StringBuilder();
            for (int i = head.length(); i > 0; i -= 2) {
                grouped.insert(0, head, Math.max(0, i - 2), i);
                if (i > 2) {
                    grouped.insert(0, ',');
                }
            }
            out.append(grouped).append(',').append(tail);
        }
        return (amount.signum() < 0 ? "-₹" : "₹") + out;
    }
}
