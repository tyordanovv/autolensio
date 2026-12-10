package com.autolendio.autolendio_analytics.adapter.out.google;

import com.autolendio.autolendio_analytics.domain.exception.auth.GoogleEmailNotVerifiedException;
import com.autolendio.autolendio_analytics.domain.exception.auth.GoogleSignInDisabledException;
import com.autolendio.autolendio_analytics.domain.exception.auth.InvalidGoogleTokenException;
import com.autolendio.autolendio_analytics.domain.model.auth.GoogleIdentity;
import com.autolendio.autolendio_analytics.domain.port.out.auth.GoogleIdTokenVerifierPort;
import com.autolendio.autolendio_analytics.infrastructure.observability.OutboundHttpClients;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwsHeader;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.LocatorAdapter;
import io.jsonwebtoken.security.Jwk;
import io.jsonwebtoken.security.JwkSet;
import io.jsonwebtoken.security.Jwks;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.security.Key;
import java.security.PublicKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Verifies Google Identity Services ID tokens locally, against Google's published signing keys.
 *
 * <p>The keys rotate every few days; they are cached for as long as Google's {@code Cache-Control}
 * allows and refetched early when a token names a key id we have not seen (at most once a minute,
 * so garbage tokens cannot turn into a stream of calls to Google). If a refresh fails while
 * cached keys exist, the stale keys keep working until the next attempt.
 */
@Component
@Slf4j
public class GoogleIdTokenVerifierAdapter implements GoogleIdTokenVerifierPort {

    static final String JWKS_URL = "https://www.googleapis.com/oauth2/v3/certs";
    private static final Set<String> ISSUERS = Set.of("accounts.google.com", "https://accounts.google.com");
    private static final Duration DEFAULT_KEY_TTL = Duration.ofHours(1);
    private static final Duration MIN_REFETCH_INTERVAL = Duration.ofMinutes(1);
    private static final long CLOCK_SKEW_SECONDS = 60;
    private static final Pattern MAX_AGE = Pattern.compile("max-age=(\\d+)");

    /** Google's key set as fetched: the JSON body and how long it may be cached. */
    record KeySetResponse(String body, Duration maxAge) {
    }

    private final String clientId;
    private final Supplier<KeySetResponse> keySetFetcher;
    private final Clock clock;

    private volatile Map<String, PublicKey> keys = Map.of();
    private volatile Instant keysExpireAt = Instant.EPOCH;
    private volatile Instant lastFetchAt = Instant.EPOCH;

    @Autowired
    public GoogleIdTokenVerifierAdapter(@Value("${app.google.client-id:}") String clientId,
                                        OutboundHttpClients httpClients) {
        this(clientId, httpFetcher(httpClients), Clock.systemUTC());
    }

    GoogleIdTokenVerifierAdapter(String clientId, Supplier<KeySetResponse> keySetFetcher, Clock clock) {
        this.clientId = clientId == null ? "" : clientId.trim();
        this.keySetFetcher = keySetFetcher;
        this.clock = clock;
    }

    @Override
    public boolean isEnabled() {
        return !clientId.isEmpty();
    }

    @Override
    public GoogleIdentity verify(String idToken) {
        if (!isEnabled()) {
            throw new GoogleSignInDisabledException();
        }
        if (idToken == null || idToken.isBlank()) {
            throw new InvalidGoogleTokenException("Missing Google credential");
        }

        Claims claims;
        try {
            claims = Jwts.parser()
                    .keyLocator(new LocatorAdapter<Key>() {
                        @Override
                        protected Key locate(JwsHeader header) {
                            return keyFor(header.getKeyId());
                        }
                    })
                    .requireAudience(clientId)
                    .clockSkewSeconds(CLOCK_SKEW_SECONDS)
                    .clock(() -> Date.from(clock.instant()))
                    .build()
                    .parseSignedClaims(idToken)
                    .getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            throw new InvalidGoogleTokenException("Google credential rejected: " + e.getMessage());
        }

        if (!ISSUERS.contains(claims.getIssuer())) {
            throw new InvalidGoogleTokenException("Google credential has an unexpected issuer");
        }
        if (claims.getExpiration() == null) {
            throw new InvalidGoogleTokenException("Google credential has no expiry");
        }
        if (!isTrue(claims.get("email_verified"))) {
            throw new GoogleEmailNotVerifiedException();
        }
        String email = claims.get("email", String.class);
        if (email == null || email.isBlank() || claims.getSubject() == null || claims.getSubject().isBlank()) {
            throw new InvalidGoogleTokenException("Google credential has no email or subject");
        }

        return new GoogleIdentity(
                claims.getSubject(),
                email.trim().toLowerCase(),
                claims.get("given_name", String.class),
                claims.get("family_name", String.class));
    }

    private static boolean isTrue(Object value) {
        // Google sends a JSON boolean today; very old tokens carried the string "true".
        return Boolean.TRUE.equals(value) || "true".equals(value);
    }

    private Key keyFor(String keyId) {
        if (keyId == null) {
            throw new InvalidGoogleTokenException("Google credential has no key id");
        }
        Instant now = clock.instant();
        boolean expired = now.isAfter(keysExpireAt);
        boolean unknownKey = !keys.containsKey(keyId);
        if (expired || (unknownKey && now.isAfter(lastFetchAt.plus(MIN_REFETCH_INTERVAL)))) {
            refreshKeys(now);
        }
        PublicKey key = keys.get(keyId);
        if (key == null) {
            throw new InvalidGoogleTokenException("Google credential is signed with an unknown key");
        }
        return key;
    }

    private synchronized void refreshKeys(Instant now) {
        // Another thread may have refreshed while this one waited for the lock.
        if (lastFetchAt.isAfter(now.minus(MIN_REFETCH_INTERVAL)) && now.isBefore(keysExpireAt)) {
            return;
        }
        lastFetchAt = now;
        try {
            KeySetResponse response = keySetFetcher.get();
            keys = parseKeys(response.body());
            Duration ttl = response.maxAge() != null ? response.maxAge() : DEFAULT_KEY_TTL;
            keysExpireAt = now.plus(ttl);
            log.debug("Loaded {} Google signing keys, valid for {}", keys.size(), ttl);
        } catch (RuntimeException e) {
            if (keys.isEmpty()) {
                throw e;
            }
            // Retry in a minute rather than on every request while Google is unreachable.
            keysExpireAt = now.plus(MIN_REFETCH_INTERVAL);
            log.warn("Could not refresh Google signing keys, keeping {} cached ones: {}", keys.size(), e.getMessage());
        }
    }

    static Map<String, PublicKey> parseKeys(String body) {
        JwkSet set = Jwks.setParser().build().parse(body);
        Map<String, PublicKey> parsed = new HashMap<>();
        for (Jwk<?> jwk : set.getKeys()) {
            if (jwk.getId() != null && jwk.toKey() instanceof PublicKey publicKey) {
                parsed.put(jwk.getId(), publicKey);
            }
        }
        if (parsed.isEmpty()) {
            throw new IllegalStateException("Google key set contains no usable public keys");
        }
        return Map.copyOf(parsed);
    }

    private static Supplier<KeySetResponse> httpFetcher(OutboundHttpClients httpClients) {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        requestFactory.setReadTimeout(Duration.ofSeconds(10));
        RestClient client = httpClients.builder("google-oauth").requestFactory(requestFactory).build();
        return () -> {
            ResponseEntity<String> response = client.get().uri(JWKS_URL).retrieve().toEntity(String.class);
            return new KeySetResponse(response.getBody(), maxAge(response.getHeaders().getCacheControl()));
        };
    }

    static Duration maxAge(String cacheControl) {
        if (cacheControl == null) {
            return null;
        }
        Matcher matcher = MAX_AGE.matcher(cacheControl);
        return matcher.find() ? Duration.ofSeconds(Long.parseLong(matcher.group(1))) : null;
    }
}
