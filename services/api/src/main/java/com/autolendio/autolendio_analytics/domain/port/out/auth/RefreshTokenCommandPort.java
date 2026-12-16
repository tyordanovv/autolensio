package com.autolendio.autolendio_analytics.domain.port.out.auth;

import com.autolendio.autolendio_analytics.domain.model.auth.RefreshToken;

import java.time.Instant;

public interface RefreshTokenCommandPort {

    RefreshToken save(RefreshToken token);

    /** Revokes every token of one session that is not revoked yet. Returns how many changed. */
    int revokeSession(String sessionId, Instant now);

    /** Revokes all of a user's sessions. */
    int revokeUserSessions(String userId, Instant now);

    /** Revokes all of a user's sessions but one: the device that is changing the password. */
    int revokeUserSessionsExcept(String userId, String keptSessionId, Instant now);

    /** Deletes tokens that expired before {@code cutoff}; an expired token is refused anyway. */
    int deleteExpiredBefore(Instant cutoff);
}
