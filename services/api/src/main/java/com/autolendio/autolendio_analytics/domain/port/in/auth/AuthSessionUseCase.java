package com.autolendio.autolendio_analytics.domain.port.in.auth;

import com.autolendio.autolendio_analytics.domain.model.auth.AuthResult;

/** Keeping a signed-in session going, and ending it. Sessions start at sign-in (login, email link, Google). */
public interface AuthSessionUseCase {

    /**
     * Swaps a refresh token for a new access token and a new refresh token.
     *
     * @throws com.autolendio.autolendio_analytics.domain.exception.auth.InvalidRefreshTokenException
     *         when the session can't continue and the person has to sign in again
     */
    AuthResult refresh(String refreshToken);

    /** Ends the session the refresh token belongs to. An unknown token is already signed out. */
    void signOut(String refreshToken);

    /** Deletes expired refresh tokens. Returns how many. */
    int purgeExpired();
}
