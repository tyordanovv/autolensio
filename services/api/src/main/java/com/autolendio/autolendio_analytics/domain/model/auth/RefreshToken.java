package com.autolendio.autolendio_analytics.domain.model.auth;

import lombok.Builder;
import lombok.Getter;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

/**
 * One refresh token: what keeps an app signed in for weeks while its access token (the JWT) lasts
 * a day. Every sign-in starts a session; each refresh swaps the presented token for a new one in
 * the same session (rotation), so a token is meant to work once. Only the SHA-256 hash is stored:
 * the plain value exists in the response that hands it out and on the device that holds it.
 */
@Getter
@Builder(toBuilder = true)
public class RefreshToken {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final Long id;
    private final String userId;
    private final String tokenHash;
    /** Shared by every token of one sign-in. The access token carries it as the {@code sid} claim. */
    private final String sessionId;
    /** When that sign-in happened: a session never outlives it by more than the maximum age. */
    private final Instant sessionStartedAt;
    private final Instant createdAt;
    private final Instant expiresAt;
    /** When this token was swapped for a successor; null while it is the newest of its session. */
    private final Instant rotatedAt;
    /** Set by sign-out, a password change or reset, or a detected reuse. */
    private final Instant revokedAt;

    /** A new random token value: 32 bytes, base64url without padding (43 characters). */
    public static String newTokenValue() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** What is stored and looked up: the hex SHA-256 of a token value. */
    public static String hash(String tokenValue) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(tokenValue.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    public boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public boolean isRotated() {
        return rotatedAt != null;
    }

    public RefreshToken markRotated(Instant now) {
        return toBuilder().rotatedAt(now).build();
    }
}
