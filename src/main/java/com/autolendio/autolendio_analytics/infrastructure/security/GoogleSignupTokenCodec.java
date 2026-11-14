package com.autolendio.autolendio_analytics.infrastructure.security;

import com.autolendio.autolendio_analytics.domain.exception.auth.GoogleSignupExpiredException;
import com.autolendio.autolendio_analytics.domain.model.auth.GoogleIdentity;
import com.autolendio.autolendio_analytics.domain.port.out.auth.GoogleSignupTokenPort;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Date;

/**
 * Signed, short-lived carrier for a verified Google identity between "continue with Google" and
 * the completed registration form.
 *
 * <p>Signed with a key <em>derived</em> from the JWT secret, never with the session key itself, so
 * a signup token can never pass {@link JwtTokenProvider}'s signature check, even after the account
 * it names exists. The audience claim is a second, independent guard.
 */
@Component
public class GoogleSignupTokenCodec implements GoogleSignupTokenPort {

    static final Duration LIFETIME = Duration.ofMinutes(30);
    private static final String AUDIENCE = "google-signup";

    private final SecretKey key;
    private final String issuer;

    public GoogleSignupTokenCodec(
            @Value("${app.jwt.secret:your-256-bit-secret-key-for-jwt-signature-here}") String jwtSecret,
            @Value("${app.jwt.issuer:car-liquidity-platform}") String issuer) {
        this.key = deriveKey(jwtSecret);
        this.issuer = issuer;
    }

    @Override
    public String issue(GoogleIdentity identity) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .subject(identity.subject())
                .issuer(issuer)
                .audience().add(AUDIENCE).and()
                .issuedAt(new Date(now))
                .expiration(new Date(now + LIFETIME.toMillis()))
                .claim("email", identity.email())
                .claim("given_name", identity.givenName())
                .claim("family_name", identity.familyName())
                .signWith(key)
                .compact();
    }

    @Override
    public GoogleIdentity parse(String signupToken) {
        if (signupToken == null || signupToken.isBlank()) {
            throw new GoogleSignupExpiredException();
        }
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .requireIssuer(issuer)
                    .requireAudience(AUDIENCE)
                    .build()
                    .parseSignedClaims(signupToken)
                    .getPayload();
            return new GoogleIdentity(
                    claims.getSubject(),
                    claims.get("email", String.class),
                    claims.get("given_name", String.class),
                    claims.get("family_name", String.class));
        } catch (JwtException | IllegalArgumentException e) {
            throw new GoogleSignupExpiredException();
        }
    }

    private static SecretKey deriveKey(String jwtSecret) {
        if (jwtSecret == null || jwtSecret.length() < 32) {
            throw new IllegalArgumentException("JWT secret must be at least 32 characters long");
        }
        try {
            byte[] material = MessageDigest.getInstance("SHA-256")
                    .digest(("google-signup:" + jwtSecret).getBytes(StandardCharsets.UTF_8));
            return Keys.hmacShaKeyFor(material);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
