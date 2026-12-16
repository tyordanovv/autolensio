package com.autolendio.autolendio_analytics.domain.exception.auth;

import com.autolendio.autolendio_analytics.domain.exception.DomainException;

/**
 * The refresh token can't continue a session: unknown, expired, revoked, replayed, or its account
 * can no longer sign in. The message is the reason, for the log; the client only learns that it
 * has to sign in again.
 */
public class InvalidRefreshTokenException extends DomainException {
    public InvalidRefreshTokenException(String reason) {
        super(reason);
    }
}
