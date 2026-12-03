package com.app.ecom.security;

import com.app.ecom.common.exception.InvalidRefreshTokenException;
import com.app.ecom.entity.RefreshToken;
import com.app.ecom.entity.User;
import com.app.ecom.repository.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

/**
 * Issues opaque refresh tokens and rotates them on every use.
 * Presenting an already-used token is treated as theft: every session of that user is revoked.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final RefreshTokenRepository refreshTokenRepository;

    @Value("${security.jwt.refresh-expiration:604800000}")
    private long refreshExpirationMs;

    public Duration lifetime() {
        return Duration.ofMillis(refreshExpirationMs);
    }

    /** Creates a new refresh token for the user and returns its raw value (to be put in a cookie). */
    @Transactional
    public String issue(User user) {
        String raw = generateRaw();
        Instant expiresAt = Instant.now().plus(lifetime());
        refreshTokenRepository.save(new RefreshToken(TokenHasher.sha256(raw), user, expiresAt));
        return raw;
    }

    /**
     * Validates the presented token, revokes it, and issues a replacement.
     *
     * @throws InvalidRefreshTokenException if the token is unknown, expired, or already used
     */
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public Rotation rotate(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidRefreshTokenException();
        }

        Instant now = Instant.now();
        RefreshToken current = refreshTokenRepository
            .findByTokenHashForUpdate(TokenHasher.sha256(raw))
            .orElseThrow(InvalidRefreshTokenException::new);

        if (current.getRevokedAt() != null) {
            // Reuse of a rotated/logged-out token: someone may hold a stolen copy.
            log.warn("Refresh token reuse detected for user id {}; revoking all sessions",
                current.getUser().getId());
            refreshTokenRepository.revokeAllForUser(current.getUser(), now);
            throw new InvalidRefreshTokenException();
        }

        if (!current.isActive(now) || !current.getUser().isActive()) {
            throw new InvalidRefreshTokenException();
        }

        current.setRevokedAt(now);
        User user = current.getUser();
        return new Rotation(user, issue(user));
    }

    /** Revokes a single refresh token (logout). Unknown or blank tokens are ignored. */
    @Transactional
    public void revoke(String raw) {
        if (raw == null || raw.isBlank()) {
            return;
        }
        refreshTokenRepository.findByTokenHashForUpdate(TokenHasher.sha256(raw))
            .filter(token -> token.getRevokedAt() == null)
            .ifPresent(token -> token.setRevokedAt(Instant.now()));
    }

    /** Signs a user out everywhere (e.g. when an admin deactivates the account). */
    @Transactional
    public void revokeAll(User user) {
        refreshTokenRepository.revokeAllForUser(user, Instant.now());
    }

    @Scheduled(fixedRateString = "${security.jwt.revoked-cleanup-ms:3600000}")
    @Transactional
    public void purgeExpired() {
        int removed = refreshTokenRepository.deleteExpired(Instant.now());
        if (removed > 0) {
            log.debug("Purged {} expired refresh tokens", removed);
        }
    }

    private static String generateRaw() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public record Rotation(User user, String refreshToken) {
    }
}
