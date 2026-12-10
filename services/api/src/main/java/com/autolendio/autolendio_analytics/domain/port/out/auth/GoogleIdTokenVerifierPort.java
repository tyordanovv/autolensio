package com.autolendio.autolendio_analytics.domain.port.out.auth;

import com.autolendio.autolendio_analytics.domain.exception.auth.InvalidGoogleTokenException;
import com.autolendio.autolendio_analytics.domain.model.auth.GoogleIdentity;

public interface GoogleIdTokenVerifierPort {

    /** True when a Google OAuth client id is configured, i.e. Google sign-in is offered. */
    boolean isEnabled();

    /**
     * Verifies a Google Identity Services ID token (signature against Google's published keys,
     * audience = our client id, issuer, expiry, {@code email_verified}).
     *
     * @throws InvalidGoogleTokenException when any check fails
     */
    GoogleIdentity verify(String idToken);
}
