package com.app.ecom.security;

import com.app.ecom.entity.RevokedToken;
import com.app.ecom.repository.RevokedTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Keeps a deny-list of logged-out access tokens (JWTs) so they stop working
 * immediately, instead of staying valid until they expire.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TokenRevocationService {

    private final RevokedTokenRepository revokedTokenRepository;

    public void revoke(String token, Instant expiresAt) {
        String hash = TokenHasher.sha256(token);
        if (revokedTokenRepository.existsByTokenHash(hash)) {
            return;
        }
        try {
            revokedTokenRepository.save(new RevokedToken(hash, expiresAt));
        } catch (DataIntegrityViolationException ex) {
            // Concurrent logout with the same token already revoked it.
        }
    }

    public boolean isRevoked(String token) {
        return revokedTokenRepository.existsByTokenHash(TokenHasher.sha256(token));
    }

    /** Expired tokens are rejected by signature/expiry checks anyway, so their rows can go. */
    @Scheduled(fixedRateString = "${security.jwt.revoked-cleanup-ms:3600000}")
    @Transactional
    public void purgeExpired() {
        int removed = revokedTokenRepository.deleteExpired(Instant.now());
        if (removed > 0) {
            log.debug("Purged {} expired revoked access tokens", removed);
        }
    }
}
