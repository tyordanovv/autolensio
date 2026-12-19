package com.autolendio.autolendio_analytics.domain.model.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * What the database keeps of a token we hand out: the hex SHA-256 of its value. Refresh tokens
 * (V44) and password-reset and email-verification tokens (V50) are stored this way, so a copy of
 * the tables can't sign anyone in, set a password or verify an address. A lookup hashes the value
 * it was given. Plain SHA-256 is enough because every value is random, never a password.
 */
public final class TokenHash {

    private TokenHash() {}

    public static String of(String tokenValue) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(tokenValue.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
