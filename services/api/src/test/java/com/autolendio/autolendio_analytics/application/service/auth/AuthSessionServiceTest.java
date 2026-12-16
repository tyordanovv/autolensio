package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.domain.exception.auth.InvalidRefreshTokenException;
import com.autolendio.autolendio_analytics.domain.model.auth.AuthResult;
import com.autolendio.autolendio_analytics.domain.model.auth.RefreshToken;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.out.auth.RefreshTokenCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.RefreshTokenQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.security.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AuthSessionServiceTest {

    private static final Instant START = Instant.parse("2026-12-10T08:00:00Z");
    private static final Duration IDLE = Duration.ofDays(60);
    private static final Duration MAX_AGE = Duration.ofDays(365);
    private static final Duration GRACE = Duration.ofSeconds(60);

    private final InMemoryRefreshTokens store = new InMemoryRefreshTokens();
    private final UserQueryPort users = mock(UserQueryPort.class);
    private final JwtTokenProvider jwt = mock(JwtTokenProvider.class);
    private final TestClock clock = new TestClock(START);
    private AuthSessionService sessions;

    private final User carrier = User.builder()
            .id(new User.UserId("user-1"))
            .email(new User.Email("firma@example.com"))
            .accountType(User.AccountType.CARRIER)
            .isActive(true)
            .emailVerified(true)
            .build();

    @BeforeEach
    void setUp() {
        sessions = new AuthSessionService(store, store, users, jwt, IDLE, MAX_AGE, GRACE, clock);
        when(users.findById("user-1")).thenReturn(Optional.of(carrier));
        when(jwt.generateToken(any(), anyString())).thenAnswer(invocation -> "jwt-for-" + invocation.getArgument(1));
        when(jwt.getExpirationTime()).thenReturn(86400L);
    }

    @Test
    void aSignInHandsOutARefreshTokenAndStoresOnlyItsHash() {
        AuthResult result = sessions.start(carrier, null);

        assertEquals(43, result.refreshToken().length());
        RefreshToken stored = store.only();
        assertEquals(RefreshToken.hash(result.refreshToken()), stored.getTokenHash());
        assertNotEquals(result.refreshToken(), stored.getTokenHash());
        assertEquals(START.plus(IDLE), stored.getExpiresAt());
        assertEquals("jwt-for-" + stored.getSessionId(), result.token(), "the access token names its session");
        assertEquals(86400, result.expiresIn());
    }

    @Test
    void eachSignInIsItsOwnSession() {
        sessions.start(carrier, null);
        sessions.start(carrier, null);

        assertEquals(2, store.tokens.stream().map(RefreshToken::getSessionId).distinct().count());
    }

    @Test
    void aRefreshSwapsTheTokenAndMovesTheExpiryForward() {
        String first = sessions.start(carrier, null).refreshToken();
        clock.advance(Duration.ofDays(10));

        AuthResult refreshed = sessions.refresh(first);

        assertNotEquals(first, refreshed.refreshToken());
        RefreshToken old = store.byValue(first);
        RefreshToken next = store.byValue(refreshed.refreshToken());
        assertEquals(clock.instant(), old.getRotatedAt());
        assertEquals(old.getSessionId(), next.getSessionId());
        assertEquals(clock.instant().plus(IDLE), next.getExpiresAt());
        assertEquals("user-1", refreshed.userId());
        assertEquals(User.AccountType.CARRIER, refreshed.accountType());
        assertNull(refreshed.nextPath());
    }

    @Test
    void aRotatedTokenStillWorksForAMomentForTwoTabsOrALostResponse() {
        String first = sessions.start(carrier, null).refreshToken();
        String second = sessions.refresh(first).refreshToken();
        clock.advance(Duration.ofSeconds(30));

        String third = sessions.refresh(first).refreshToken();

        assertNotEquals(second, third);
        assertDoesNotThrow(() -> sessions.refresh(second), "the first successor is still good");
    }

    @Test
    void aTokenReplayedAfterTheGracePeriodEndsTheWholeSession() {
        String first = sessions.start(carrier, null).refreshToken();
        String second = sessions.refresh(first).refreshToken();
        clock.advance(Duration.ofMinutes(5));

        assertThrows(InvalidRefreshTokenException.class, () -> sessions.refresh(first));
        assertThrows(InvalidRefreshTokenException.class, () -> sessions.refresh(second),
                "whoever holds the newest token is signed out too");
        assertTrue(store.tokens.stream().allMatch(RefreshToken::isRevoked));
    }

    @Test
    void aSessionUnusedForTheIdlePeriodIsOver() {
        String first = sessions.start(carrier, null).refreshToken();
        clock.advance(IDLE.plusMinutes(1));

        assertThrows(InvalidRefreshTokenException.class, () -> sessions.refresh(first));
    }

    @Test
    void aSessionInDailyUseStillEndsAtItsMaximumAge() {
        String token = sessions.start(carrier, null).refreshToken();
        for (int i = 0; i < 6; i++) {
            clock.advance(Duration.ofDays(59));
            token = sessions.refresh(token).refreshToken();
        }
        assertEquals(START.plus(MAX_AGE), store.byValue(token).getExpiresAt(), "day 354: capped at a year after sign-in");

        clock.advance(Duration.ofDays(59));
        String last = token;
        assertThrows(InvalidRefreshTokenException.class, () -> sessions.refresh(last));
    }

    @Test
    void anUnknownTokenIsRefused() {
        assertThrows(InvalidRefreshTokenException.class, () -> sessions.refresh("not-a-token"));
    }

    @Test
    void anAccountThatCanNoLongerSignInIsRefusedAndItsSessionEnds() {
        String first = sessions.start(carrier, null).refreshToken();
        when(users.findById("user-1")).thenReturn(Optional.of(carrier.toBuilder().isActive(false).build()));

        assertThrows(InvalidRefreshTokenException.class, () -> sessions.refresh(first));
        assertTrue(store.byValue(first).isRevoked());
    }

    @Test
    void signingOutEndsTheSession() {
        String first = sessions.start(carrier, null).refreshToken();
        String second = sessions.refresh(first).refreshToken();

        sessions.signOut(second);

        assertThrows(InvalidRefreshTokenException.class, () -> sessions.refresh(second));
        assertThrows(InvalidRefreshTokenException.class, () -> sessions.refresh(first), "inside the grace period too");
    }

    @Test
    void signingOutWithAnUnknownTokenIsQuietlyDone() {
        assertDoesNotThrow(() -> sessions.signOut("not-a-token"));
    }

    @Test
    void aPasswordChangeEndsTheOtherDevicesButNotThisOne() {
        String phone = sessions.start(carrier, null).refreshToken();
        String laptop = sessions.start(carrier, null).refreshToken();

        sessions.endOtherSessions("user-1", store.byValue(phone).getSessionId());

        assertDoesNotThrow(() -> sessions.refresh(phone));
        assertThrows(InvalidRefreshTokenException.class, () -> sessions.refresh(laptop));
    }

    @Test
    void aPasswordChangeFromAnOldAccessTokenEndsEverySession() {
        String phone = sessions.start(carrier, null).refreshToken();

        sessions.endOtherSessions("user-1", null);

        assertThrows(InvalidRefreshTokenException.class, () -> sessions.refresh(phone));
    }

    @Test
    void aPasswordResetEndsEverySession() {
        String phone = sessions.start(carrier, null).refreshToken();
        String laptop = sessions.start(carrier, null).refreshToken();

        sessions.endAllSessions("user-1");

        assertThrows(InvalidRefreshTokenException.class, () -> sessions.refresh(phone));
        assertThrows(InvalidRefreshTokenException.class, () -> sessions.refresh(laptop));
    }

    @Test
    void thePurgeDeletesOnlyExpiredTokens() {
        sessions.start(carrier, null);
        clock.advance(IDLE.plusDays(1));
        String fresh = sessions.start(carrier, null).refreshToken();

        assertEquals(1, sessions.purgeExpired());
        assertEquals(RefreshToken.hash(fresh), store.only().getTokenHash());
    }

    @Test
    void theAccessTokenIsSignedForTheSessionItContinues() {
        String first = sessions.start(carrier, null).refreshToken();
        String sessionId = store.byValue(first).getSessionId();

        sessions.refresh(first);

        verify(jwt, times(2)).generateToken(eq(carrier), eq(sessionId));
    }

    /** The port's contract, as the SQL in RefreshTokenJpaRepository implements it. */
    private static final class InMemoryRefreshTokens implements RefreshTokenCommandPort, RefreshTokenQueryPort {

        final List<RefreshToken> tokens = new ArrayList<>();
        private long nextId = 1;

        @Override
        public RefreshToken save(RefreshToken token) {
            RefreshToken saved = token.getId() == null ? token.toBuilder().id(nextId++).build() : token;
            tokens.removeIf(t -> t.getId().equals(saved.getId()));
            tokens.add(saved);
            return saved;
        }

        @Override
        public Optional<RefreshToken> findByHash(String tokenHash) {
            return tokens.stream().filter(t -> t.getTokenHash().equals(tokenHash)).findFirst();
        }

        @Override
        public int revokeSession(String sessionId, Instant now) {
            return revoke(t -> t.getSessionId().equals(sessionId), now);
        }

        @Override
        public int revokeUserSessions(String userId, Instant now) {
            return revoke(t -> t.getUserId().equals(userId), now);
        }

        @Override
        public int revokeUserSessionsExcept(String userId, String keptSessionId, Instant now) {
            return revoke(t -> t.getUserId().equals(userId) && !t.getSessionId().equals(keptSessionId), now);
        }

        @Override
        public int deleteExpiredBefore(Instant cutoff) {
            int before = tokens.size();
            tokens.removeIf(t -> t.getExpiresAt().isBefore(cutoff));
            return before - tokens.size();
        }

        RefreshToken byValue(String value) {
            return findByHash(RefreshToken.hash(value)).orElseThrow();
        }

        RefreshToken only() {
            assertEquals(1, tokens.size());
            return tokens.getFirst();
        }

        private int revoke(Predicate<RefreshToken> match, Instant now) {
            int count = 0;
            for (int i = 0; i < tokens.size(); i++) {
                RefreshToken t = tokens.get(i);
                if (t.getRevokedAt() == null && match.test(t)) {
                    tokens.set(i, t.toBuilder().revokedAt(now).build());
                    count++;
                }
            }
            return count;
        }
    }

    private static final class TestClock extends Clock {
        private Instant now;

        TestClock(Instant start) {
            this.now = start;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
