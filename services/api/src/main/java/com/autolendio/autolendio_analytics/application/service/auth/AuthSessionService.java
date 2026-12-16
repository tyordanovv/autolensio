package com.autolendio.autolendio_analytics.application.service.auth;

import com.autolendio.autolendio_analytics.domain.exception.auth.InvalidRefreshTokenException;
import com.autolendio.autolendio_analytics.domain.model.auth.AuthResult;
import com.autolendio.autolendio_analytics.domain.model.auth.RefreshToken;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.in.auth.AuthSessionUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.auth.RefreshTokenCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.RefreshTokenQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.security.JwtTokenProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Signed-in sessions: a short-lived access token (the JWT, {@code app.jwt.expiration}) plus a
 * refresh token the app swaps for a new pair whenever the access token runs out. A session lasts
 * as long as it is used at least once every {@code idle} period, and at most {@code maxAge} after
 * the sign-in that started it.
 * <p>
 * Each refresh token is meant to work once (rotation). Within {@code reuseGrace} of its rotation
 * it still works, for two tabs refreshing at once or a response lost on a bad connection. After
 * that, a second use means a copy exists somewhere else, and the whole session ends: the owner
 * signs in again, and whoever holds the copy is locked out.
 */
@Service
@Transactional
@Slf4j
public class AuthSessionService implements AuthSessionUseCase {

    private final RefreshTokenCommandPort tokenCommandPort;
    private final RefreshTokenQueryPort tokenQueryPort;
    private final UserQueryPort userQueryPort;
    private final JwtTokenProvider jwtTokenProvider;
    private final Duration idle;
    private final Duration maxAge;
    private final Duration reuseGrace;
    private final Clock clock;

    @Autowired
    public AuthSessionService(RefreshTokenCommandPort tokenCommandPort,
                              RefreshTokenQueryPort tokenQueryPort,
                              UserQueryPort userQueryPort,
                              JwtTokenProvider jwtTokenProvider,
                              @Value("${app.jwt.refresh.idle-days:60}") long idleDays,
                              @Value("${app.jwt.refresh.max-days:365}") long maxDays,
                              @Value("${app.jwt.refresh.reuse-grace-seconds:60}") long reuseGraceSeconds) {
        this(tokenCommandPort, tokenQueryPort, userQueryPort, jwtTokenProvider,
                Duration.ofDays(idleDays), Duration.ofDays(maxDays), Duration.ofSeconds(reuseGraceSeconds),
                Clock.systemUTC());
    }

    AuthSessionService(RefreshTokenCommandPort tokenCommandPort,
                       RefreshTokenQueryPort tokenQueryPort,
                       UserQueryPort userQueryPort,
                       JwtTokenProvider jwtTokenProvider,
                       Duration idle,
                       Duration maxAge,
                       Duration reuseGrace,
                       Clock clock) {
        this.tokenCommandPort = tokenCommandPort;
        this.tokenQueryPort = tokenQueryPort;
        this.userQueryPort = userQueryPort;
        this.jwtTokenProvider = jwtTokenProvider;
        this.idle = idle;
        this.maxAge = maxAge;
        this.reuseGrace = reuseGrace;
        this.clock = clock;
    }

    /**
     * Starts a session for someone who has just proved who they are: password, email link or Google.
     *
     * @param nextPath where the app should land next, or null for its default page
     */
    public AuthResult start(User user, String nextPath) {
        Instant now = clock.instant();
        String sessionId = UUID.randomUUID().toString();
        String refreshToken = issue(user.getId().value(), sessionId, now, now);
        return result(user, sessionId, refreshToken, nextPath);
    }

    // No rollback on refusal: a revocation made on the way to refusing (a replayed token, an
    // account that can no longer sign in) must stay revoked.
    @Override
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public AuthResult refresh(String presentedToken) {
        Instant now = clock.instant();
        RefreshToken token = tokenQueryPort.findByHash(RefreshToken.hash(presentedToken))
                .orElseThrow(() -> new InvalidRefreshTokenException("unknown token"));

        if (token.isRevoked()) {
            throw new InvalidRefreshTokenException("revoked: sessionId=" + token.getSessionId());
        }
        if (token.isExpired(now)) {
            throw new InvalidRefreshTokenException("expired: sessionId=" + token.getSessionId());
        }
        if (token.isRotated() && now.isAfter(token.getRotatedAt().plus(reuseGrace))) {
            tokenCommandPort.revokeSession(token.getSessionId(), now);
            log.warn("Refresh token used again after rotation, session revoked: userId={}, sessionId={}",
                    token.getUserId(), token.getSessionId());
            throw new InvalidRefreshTokenException("reused: sessionId=" + token.getSessionId());
        }

        User user = userQueryPort.findById(token.getUserId()).filter(User::isActive).orElse(null);
        if (user == null) {
            tokenCommandPort.revokeSession(token.getSessionId(), now);
            throw new InvalidRefreshTokenException("account can't sign in: userId=" + token.getUserId());
        }

        if (!token.isRotated()) {
            tokenCommandPort.save(token.markRotated(now));
        }
        String next = issue(token.getUserId(), token.getSessionId(), token.getSessionStartedAt(), now);
        return result(user, token.getSessionId(), next, null);
    }

    @Override
    public void signOut(String presentedToken) {
        tokenQueryPort.findByHash(RefreshToken.hash(presentedToken)).ifPresent(token -> {
            tokenCommandPort.revokeSession(token.getSessionId(), clock.instant());
            log.info("Signed out: userId={}, sessionId={}", token.getUserId(), token.getSessionId());
        });
    }

    /**
     * After a password change: every other device has to sign in with the new password. The one
     * that changed it keeps its session; null (an access token from before sessions existed) keeps none.
     */
    public void endOtherSessions(String userId, String keptSessionId) {
        Instant now = clock.instant();
        int revoked = keptSessionId == null
                ? tokenCommandPort.revokeUserSessions(userId, now)
                : tokenCommandPort.revokeUserSessionsExcept(userId, keptSessionId, now);
        log.info("Password changed, other sessions ended: userId={}, tokensRevoked={}", userId, revoked);
    }

    /** After a password reset: whoever knew the old password is signed out everywhere. */
    public void endAllSessions(String userId) {
        int revoked = tokenCommandPort.revokeUserSessions(userId, clock.instant());
        log.info("Password reset, all sessions ended: userId={}, tokensRevoked={}", userId, revoked);
    }

    @Override
    public int purgeExpired() {
        int deleted = tokenCommandPort.deleteExpiredBefore(clock.instant());
        if (deleted > 0) {
            log.info("Deleted {} expired refresh tokens", deleted);
        }
        return deleted;
    }

    private String issue(String userId, String sessionId, Instant sessionStartedAt, Instant now) {
        String value = RefreshToken.newTokenValue();
        Instant idleExpiry = now.plus(idle);
        Instant ceiling = sessionStartedAt.plus(maxAge);
        tokenCommandPort.save(RefreshToken.builder()
                .userId(userId)
                .tokenHash(RefreshToken.hash(value))
                .sessionId(sessionId)
                .sessionStartedAt(sessionStartedAt)
                .createdAt(now)
                .expiresAt(idleExpiry.isBefore(ceiling) ? idleExpiry : ceiling)
                .build());
        return value;
    }

    private AuthResult result(User user, String sessionId, String refreshToken, String nextPath) {
        return new AuthResult(
                jwtTokenProvider.generateToken(user, sessionId),
                jwtTokenProvider.getExpirationTime(),
                user.getId().value(),
                user.getEmail().value(),
                user.getAccountType(),
                nextPath,
                refreshToken);
    }
}
