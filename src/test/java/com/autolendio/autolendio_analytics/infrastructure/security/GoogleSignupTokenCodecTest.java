package com.autolendio.autolendio_analytics.infrastructure.security;

import com.autolendio.autolendio_analytics.domain.exception.auth.GoogleSignupExpiredException;
import com.autolendio.autolendio_analytics.domain.model.auth.GoogleIdentity;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.infrastructure.exception.JwtAuthenticationException;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class GoogleSignupTokenCodecTest {

    private static final String SECRET = "test-secret-test-secret-test-secret-test-secret";
    private static final String ISSUER = "car-liquidity-platform";
    private static final GoogleIdentity IDENTITY =
            new GoogleIdentity("google-sub-1", "ivan@gmail.com", "Иван", "Петров");

    private final GoogleSignupTokenCodec codec = new GoogleSignupTokenCodec(SECRET, ISSUER);

    private static JwtTokenProvider sessionTokens() {
        JwtTokenProvider provider = new JwtTokenProvider();
        ReflectionTestUtils.setField(provider, "jwtSecret", SECRET);
        ReflectionTestUtils.setField(provider, "jwtExpirationMs", 86_400_000L);
        ReflectionTestUtils.setField(provider, "jwtIssuer", ISSUER);
        return provider;
    }

    @Test
    void roundTripsTheVerifiedIdentity() {
        assertEquals(IDENTITY, codec.parse(codec.issue(IDENTITY)));
    }

    @Test
    void rejectsATamperedToken() {
        String token = codec.issue(IDENTITY);
        String tampered = token.substring(0, token.length() - 4) + "AAAA";

        assertThrows(GoogleSignupExpiredException.class, () -> codec.parse(tampered));
        assertThrows(GoogleSignupExpiredException.class, () -> codec.parse(null));
    }

    @Test
    void aSignupTokenIsNeverASessionToken() {
        String signupToken = codec.issue(IDENTITY);

        assertThrows(JwtAuthenticationException.class, () -> sessionTokens().validateAndGetClaims(signupToken));
    }

    @Test
    void aSessionTokenIsNeverASignupToken() {
        User user = User.builder()
                .id(new User.UserId("user-1"))
                .email(new User.Email("ivan@gmail.com"))
                .build();
        String sessionToken = sessionTokens().generateToken(user);

        assertThrows(GoogleSignupExpiredException.class, () -> codec.parse(sessionToken));
    }

    @Test
    void aTokenFromAnotherDeploymentSecretIsRejected() {
        String foreign = new GoogleSignupTokenCodec("another-secret-another-secret-another-secret", ISSUER).issue(IDENTITY);

        assertThrows(GoogleSignupExpiredException.class, () -> codec.parse(foreign));
    }
}
