package com.app.ecom.controller;

import com.app.ecom.common.exception.InvalidRefreshTokenException;
import com.app.ecom.common.response.ApiError;
import com.app.ecom.dto.ForgotPasswordRequest;
import java.util.Map;
import com.app.ecom.dto.AuthResponse;
import com.app.ecom.dto.LoginRequest;
import com.app.ecom.dto.RefreshResponse;
import com.app.ecom.dto.RegisterRequest;
import com.app.ecom.dto.UserResponse;
import com.app.ecom.entity.User;
import com.app.ecom.security.RefreshTokenCookies;
import com.app.ecom.security.AuthRateLimits;
import com.app.ecom.security.RefreshTokenService;
import com.app.ecom.service.AuthService;
import com.app.ecom.service.AuthService.AuthSession;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Auth", description = "Register, login, token refresh, logout and current user")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final RefreshTokenService refreshTokenService;
    private final RefreshTokenCookies refreshTokenCookies;
    private final AuthRateLimits authLimits;

    @SecurityRequirements
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(
        @Valid @RequestBody RegisterRequest request,
        HttpServletRequest http
    ) {
        authLimits.perClient(http);
        return withRefreshCookie(authService.register(request), HttpStatus.CREATED);
    }

    @SecurityRequirements
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
        @Valid @RequestBody LoginRequest request,
        HttpServletRequest http
    ) {
        authLimits.perClient(http);
        authLimits.perAccount(request.getEmail());
        return withRefreshCookie(authService.login(request));
    }

    /** The signed-in user, including their role. 401 when not signed in. */
    @GetMapping("/me")
    public ResponseEntity<?> me(@AuthenticationPrincipal User user) {
        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiError.of("Not authenticated."));
        }
        return ResponseEntity.ok(UserResponse.from(user));
    }

    /** Reads the refresh token from its HttpOnly cookie and returns a new access token. */
    @SecurityRequirements
    @PostMapping("/refresh")
    public ResponseEntity<?> refresh(
        @CookieValue(name = RefreshTokenCookies.NAME, required = false) String refreshToken
    ) {
        try {
            return withRefreshCookie(authService.refresh(refreshToken));
        } catch (InvalidRefreshTokenException ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookies.clear().toString())
                .body(ApiError.of(ex.getMessage()));
        }
    }

    /**
     * Starts a password reset. Always answers the same way, so it can't be used to find
     * out which emails are registered. Sending the reset email is not implemented yet.
     */
    @SecurityRequirements
    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, String>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request,
                                                              HttpServletRequest http) {
        authLimits.perClient(http);
        return ResponseEntity.ok(Map.of("message", "If that email is registered, a reset link is on its way."));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
        @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
        @CookieValue(name = RefreshTokenCookies.NAME, required = false) String refreshToken
    ) {
        authService.logout(authorization, refreshToken);
        return ResponseEntity.noContent()
            .header(HttpHeaders.SET_COOKIE, refreshTokenCookies.clear().toString())
            .build();
    }

    private <T> ResponseEntity<T> withRefreshCookie(AuthSession<T> session) {
        return withRefreshCookie(session, HttpStatus.OK);
    }

    private <T> ResponseEntity<T> withRefreshCookie(AuthSession<T> session, HttpStatus status) {
        return ResponseEntity.status(status)
            .header(
                HttpHeaders.SET_COOKIE,
                refreshTokenCookies.create(session.refreshToken(), refreshTokenService.lifetime()).toString()
            )
            .body(session.body());
    }
}
