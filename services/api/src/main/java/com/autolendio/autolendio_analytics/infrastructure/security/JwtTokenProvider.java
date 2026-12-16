package com.autolendio.autolendio_analytics.infrastructure.security;

import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.infrastructure.exception.JwtAuthenticationException;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Slf4j
@Component
public class JwtTokenProvider {

    @Value("${app.jwt.secret:your-256-bit-secret-key-for-jwt-signature-here}")
    private String jwtSecret;

    @Value("${app.jwt.expiration:86400000}") // 24 hours in milliseconds
    private long jwtExpirationMs;

    @Value("${app.jwt.issuer:car-liquidity-platform}")
    private String jwtIssuer;

    private SecretKey getSigningKey() {
        if (jwtSecret.length() < 32) {
            throw new IllegalArgumentException("JWT secret must be at least 32 characters long");
        }
        return Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
    }

    /** The session (AuthSessionService) an access token belongs to, so a password change can keep it. */
    public static final String SESSION_ID_CLAIM = "sid";

    public String generateToken(User user) {
        return generateToken(user, null);
    }

    public String generateToken(User user, String sessionId) {
        JwtBuilder builder = Jwts.builder()
                .subject(user.getEmail().value())
                .issuer(jwtIssuer)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + jwtExpirationMs))
                .claim("userId", user.getId().value())
                .claim("email", user.getEmail().value())
                .claim("role", "DEALER");
        if (sessionId != null) {
            builder.claim(SESSION_ID_CLAIM, sessionId);
        }
        return builder.signWith(getSigningKey()).compact();
    }

    public long getExpirationTime() {
        return jwtExpirationMs / 1000;
    }

    public Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .requireIssuer(jwtIssuer)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public Claims validateAndGetClaims(String token) {
        try {
            return parseClaims(token);
        } catch (ExpiredJwtException e) {
            throw new JwtAuthenticationException("JWT_EXPIRED", e);
        } catch (JwtException e) {
            throw new JwtAuthenticationException("JWT_INVALID", e);
        } catch (Exception e) {
            throw new JwtAuthenticationException("JWT_ERROR", e);
        }
    }

    public String extractEmail(String token) {
        return parseClaims(token).getSubject();
    }

    public String extractRole(String token) {
        return parseClaims(token).get("role", String.class);
    }
}