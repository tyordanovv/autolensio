package com.autolendio.autolendio_analytics.adapter.out.google;

import com.autolendio.autolendio_analytics.domain.exception.auth.GoogleEmailNotVerifiedException;
import com.autolendio.autolendio_analytics.domain.exception.auth.GoogleSignInDisabledException;
import com.autolendio.autolendio_analytics.domain.exception.auth.InvalidGoogleTokenException;
import com.autolendio.autolendio_analytics.domain.model.auth.GoogleIdentity;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class GoogleIdTokenVerifierAdapterTest {

    private static final String CLIENT_ID = "1234-abc.apps.googleusercontent.com";
    private static final Instant NOW = Instant.parse("2026-11-14T10:00:00Z");

    private static KeyPair googleKey;
    private static KeyPair otherKey;

    private final AtomicInteger fetches = new AtomicInteger();
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    @BeforeAll
    static void generateKeys() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        googleKey = generator.generateKeyPair();
        otherKey = generator.generateKeyPair();
    }

    private GoogleIdTokenVerifierAdapter verifier() {
        return new GoogleIdTokenVerifierAdapter(CLIENT_ID, () -> {
            fetches.incrementAndGet();
            return new GoogleIdTokenVerifierAdapter.KeySetResponse(
                    jwks("google-key-1", (RSAPublicKey) googleKey.getPublic()), Duration.ofHours(6));
        }, clock);
    }

    /** Google's v3/certs shape. */
    private static String jwks(String kid, RSAPublicKey key) {
        return """
                {"keys":[{"kty":"RSA","alg":"RS256","use":"sig","kid":"%s","n":"%s","e":"%s"}]}
                """.formatted(kid, base64Url(key.getModulus()), base64Url(key.getPublicExponent()));
    }

    private static String base64Url(BigInteger value) {
        byte[] bytes = value.toByteArray();
        if (bytes.length > 1 && bytes[0] == 0) {
            bytes = Arrays.copyOfRange(bytes, 1, bytes.length);
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static JwtBuilder googleToken() {
        return Jwts.builder()
                .header().keyId("google-key-1").and()
                .issuer("https://accounts.google.com")
                .audience().add(CLIENT_ID).and()
                .subject("110248495921238986420")
                .issuedAt(Date.from(NOW.minusSeconds(60)))
                .expiration(Date.from(NOW.plus(Duration.ofMinutes(59))))
                .claim("email", "Ivan.Petrov@Gmail.com")
                .claim("email_verified", true)
                .claim("given_name", "Иван")
                .claim("family_name", "Петров")
                .signWith(googleKey.getPrivate(), Jwts.SIG.RS256);
    }

    @Test
    void acceptsAValidTokenAndNormalizesTheEmail() {
        GoogleIdentity identity = verifier().verify(googleToken().compact());

        assertEquals("110248495921238986420", identity.subject());
        assertEquals("ivan.petrov@gmail.com", identity.email());
        assertEquals("Иван", identity.givenName());
        assertEquals("Петров", identity.familyName());
    }

    @Test
    void acceptsTheIssuerWithoutScheme() {
        assertDoesNotThrow(() -> verifier().verify(googleToken().issuer("accounts.google.com").compact()));
    }

    @Test
    void cachesGoogleKeysAcrossVerifications() {
        GoogleIdTokenVerifierAdapter verifier = verifier();
        verifier.verify(googleToken().compact());
        verifier.verify(googleToken().compact());

        assertEquals(1, fetches.get());
    }

    @Test
    void rejectsATokenIssuedForAnotherClient() {
        String token = googleToken().audience().single("someone-else.apps.googleusercontent.com").compact();

        assertThrows(InvalidGoogleTokenException.class, () -> verifier().verify(token));
    }

    @Test
    void rejectsAnotherIssuer() {
        String token = googleToken().issuer("https://evil.example.com").compact();

        assertThrows(InvalidGoogleTokenException.class, () -> verifier().verify(token));
    }

    @Test
    void rejectsAnExpiredToken() {
        String token = googleToken()
                .issuedAt(Date.from(NOW.minus(Duration.ofHours(2))))
                .expiration(Date.from(NOW.minus(Duration.ofHours(1))))
                .compact();

        assertThrows(InvalidGoogleTokenException.class, () -> verifier().verify(token));
    }

    @Test
    void rejectsAnEmailGoogleHasNotVerified() {
        String token = googleToken().claim("email_verified", false).compact();

        assertThrows(GoogleEmailNotVerifiedException.class, () -> verifier().verify(token));
    }

    @Test
    void rejectsATokenSignedWithSomeoneElsesKey() {
        String forged = googleToken().signWith(otherKey.getPrivate(), Jwts.SIG.RS256).compact();

        assertThrows(InvalidGoogleTokenException.class, () -> verifier().verify(forged));
    }

    @Test
    void rejectsAnHmacTokenEvenWithAKnownKeyId() {
        String forged = googleToken()
                .signWith(Keys.hmacShaKeyFor(new byte[32]), Jwts.SIG.HS256)
                .compact();

        assertThrows(InvalidGoogleTokenException.class, () -> verifier().verify(forged));
    }

    @Test
    void anUnknownKeyIdTriggersOneRefetchThenIsRejected() {
        GoogleIdTokenVerifierAdapter verifier = verifier();
        verifier.verify(googleToken().compact());

        String unknownKid = googleToken().header().keyId("rotated-key").and().compact();
        assertThrows(InvalidGoogleTokenException.class, () -> verifier.verify(unknownKid));
        assertThrows(InvalidGoogleTokenException.class, () -> verifier.verify(unknownKid));

        // A refetch for the unknown kid is allowed once a minute, not once per request.
        assertEquals(1, fetches.get(), "the first fetch was under a minute ago, so no refetch yet");
    }

    @Test
    void rejectsGarbage() {
        assertThrows(InvalidGoogleTokenException.class, () -> verifier().verify("not-a-jwt"));
        assertThrows(InvalidGoogleTokenException.class, () -> verifier().verify(""));
    }

    @Test
    void isDisabledWithoutAClientId() {
        GoogleIdTokenVerifierAdapter disabled = new GoogleIdTokenVerifierAdapter("  ", () -> {
            throw new AssertionError("must not fetch keys");
        }, clock);

        assertFalse(disabled.isEnabled());
        assertThrows(GoogleSignInDisabledException.class, () -> disabled.verify(googleToken().compact()));
    }

    @Test
    void readsMaxAgeFromCacheControl() {
        assertEquals(Duration.ofSeconds(19845), GoogleIdTokenVerifierAdapter.maxAge("public, max-age=19845, must-revalidate, no-transform"));
        assertNull(GoogleIdTokenVerifierAdapter.maxAge("no-cache"));
        assertNull(GoogleIdTokenVerifierAdapter.maxAge(null));
    }
}
