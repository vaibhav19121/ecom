package com.app.ecom.service;

import com.app.ecom.common.exception.ConflictException;
import com.app.ecom.dto.UserResponse;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.Map;

import com.app.ecom.dto.AuthResponse;
import com.app.ecom.dto.LoginRequest;
import com.app.ecom.dto.RefreshResponse;
import com.app.ecom.dto.RegisterRequest;
import com.app.ecom.entity.User;
import com.app.ecom.enums.Role;
import com.app.ecom.repository.UserRepository;
import com.app.ecom.security.JwtService;
import com.app.ecom.security.RefreshTokenService;
import com.app.ecom.security.TokenRevocationService;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String TOKEN_TYPE = "Bearer";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final TokenRevocationService tokenRevocationService;
    private final RefreshTokenService refreshTokenService;

    /**
     * What an auth call hands back to the controller: the JSON body, plus the raw
     * refresh token that goes into the HttpOnly cookie (never into the body).
     */
    public record AuthSession<T>(T body, String refreshToken) {
    }

    @Transactional
    public AuthSession<AuthResponse> register(RegisterRequest request) {

        String email = request.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException(
                "An account with this email already exists.",
                "email_taken",
                Map.of("email", "This email is already registered.")
            );
        }

        User user = new User();

        user.setName(request.getName().trim());
        user.setEmail(email);
        user.setPhone(request.getPhone() == null || request.getPhone().isBlank() ? null : request.getPhone().trim());
        user.setPassword(
            passwordEncoder.encode(request.getPassword())
        );

        user.setRole(Role.USER);

        User savedUser = userRepository.save(user);

        return startSession(savedUser);
    }

    @Transactional
    public AuthSession<AuthResponse> login(LoginRequest request) {

        String email = request.getEmail().trim().toLowerCase();
        authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(email, request.getPassword())
        );

        User user = userRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() ->
                new UsernameNotFoundException("User not found")
            );

        user.setLastLoginAt(LocalDateTime.now());
        return startSession(user);
    }

    /**
     * Exchanges a refresh token for a new access token, rotating the refresh token.
     *
     * @throws com.app.ecom.common.exception.InvalidRefreshTokenException if the token is invalid
     */
    public AuthSession<RefreshResponse> refresh(String refreshToken) {

        RefreshTokenService.Rotation rotation = refreshTokenService.rotate(refreshToken);

        String accessToken = jwtService.generateToken(rotation.user());

        return new AuthSession<>(
            new RefreshResponse(accessToken, TOKEN_TYPE),
            rotation.refreshToken()
        );
    }

    /**
     * Revokes the caller's access token and refresh token. Idempotent: missing,
     * malformed or already-expired tokens are ignored, so logout always succeeds.
     */
    public void logout(String authorizationHeader, String refreshToken) {

        refreshTokenService.revoke(refreshToken);

        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            return;
        }

        String accessToken = authorizationHeader.substring(7);

        try {
            Instant expiresAt = jwtService.extractExpiration(accessToken).toInstant();
            tokenRevocationService.revoke(accessToken, expiresAt);
        } catch (JwtException | IllegalArgumentException ex) {
            // Invalid or expired token: nothing to revoke.
        }
    }

    private AuthSession<AuthResponse> startSession(User user) {

        String accessToken = jwtService.generateToken(user);
        String refreshToken = refreshTokenService.issue(user);

        AuthResponse body = new AuthResponse(UserResponse.from(user), accessToken, TOKEN_TYPE);

        return new AuthSession<>(body, refreshToken);
    }
}
