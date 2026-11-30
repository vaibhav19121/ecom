package com.app.ecom.service;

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

    public AuthSession<AuthResponse> register(RegisterRequest request) {

        if (userRepository.existsByEmail(request.getEmail())) {
            throw new RuntimeException("Email already registered");
        }

        User user = new User();

        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setPassword(
            passwordEncoder.encode(request.getPassword())
        );

        user.setRole(Role.USER);

        User savedUser = userRepository.save(user);

        return startSession(savedUser);
    }

    public AuthSession<AuthResponse> login(LoginRequest request) {

        authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(
                request.getEmail(),
                request.getPassword()
            )
        );

        User user = userRepository.findByEmail(request.getEmail())
            .orElseThrow(() ->
                new UsernameNotFoundException("User not found")
            );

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

        AuthResponse body = new AuthResponse(
            user.getId(),
            user.getName(),
            user.getEmail(),
            user.getRole(),
            accessToken,
            TOKEN_TYPE
        );

        return new AuthSession<>(body, refreshToken);
    }
}
