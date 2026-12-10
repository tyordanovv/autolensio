package com.autolendio.autolendio_analytics.domain.exception.auth;

import com.autolendio.autolendio_analytics.domain.exception.DomainException;

/** No Google OAuth client id is configured on this deployment ({@code app.google.client-id}). */
public class GoogleSignInDisabledException extends DomainException {
    public GoogleSignInDisabledException() {
        super("Google sign-in is not configured");
    }
}
