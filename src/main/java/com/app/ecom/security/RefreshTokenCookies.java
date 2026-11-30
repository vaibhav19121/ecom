package com.app.ecom.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

/** Builds the HttpOnly cookie that carries the refresh token. */
@Component
public class RefreshTokenCookies {

    public static final String NAME = "refresh_token";

    /** Only sent to /api/auth/* (refresh and logout), never to the rest of the API. */
    private static final String PATH = "/api/auth";

    @Value("${security.jwt.refresh-cookie.secure:true}")
    private boolean secure;

    @Value("${security.jwt.refresh-cookie.same-site:Strict}")
    private String sameSite;

    public ResponseCookie create(String refreshToken, Duration maxAge) {
        return base(refreshToken).maxAge(maxAge).build();
    }

    public ResponseCookie clear() {
        return base("").maxAge(0).build();
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(NAME, value)
            .httpOnly(true)
            .secure(secure)
            .sameSite(sameSite)
            .path(PATH);
    }
}
