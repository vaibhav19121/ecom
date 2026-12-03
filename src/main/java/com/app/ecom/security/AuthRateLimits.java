package com.app.ecom.security;

import com.app.ecom.common.ratelimit.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Locale;

/**
 * Brute-force protection for the public auth endpoints. Two independent limits:
 * per client address (all auth calls) and per account (sign-in attempts for one email).
 * Uses the socket address only: X-Forwarded-For is client-controlled unless the app sits
 * behind a trusted proxy (configure server.forward-headers-strategy there instead).
 */
@Component
public class AuthRateLimits {

    private static final Duration WINDOW = Duration.ofMinutes(15);

    private final RateLimiter limiter;
    private final int perClient;
    private final int perAccount;

    public AuthRateLimits(RateLimiter limiter,
                          @Value("${app.rate-limit.auth-per-client:50}") int perClient,
                          @Value("${app.rate-limit.login-per-account:10}") int perAccount) {
        this.limiter = limiter;
        this.perClient = perClient;
        this.perAccount = perAccount;
    }

    public void perClient(HttpServletRequest request) {
        limiter.check("auth-client", request.getRemoteAddr(), perClient, WINDOW,
            "Too many attempts from this network. Please try again in a few minutes.");
    }

    public void perAccount(String email) {
        if (email == null || email.isBlank()) {
            return;
        }
        limiter.check("login-account", email.trim().toLowerCase(Locale.ROOT), perAccount, WINDOW,
            "Too many sign-in attempts for this account. Please try again in 15 minutes.");
    }
}
