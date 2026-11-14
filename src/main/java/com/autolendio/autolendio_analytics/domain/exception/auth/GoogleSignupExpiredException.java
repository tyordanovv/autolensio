package com.autolendio.autolendio_analytics.domain.exception.auth;

import com.autolendio.autolendio_analytics.domain.exception.DomainException;

/** The signup token from the Google step is missing, tampered with or past its expiry. */
public class GoogleSignupExpiredException extends DomainException {
    public GoogleSignupExpiredException() {
        super("Google sign-up session expired, please continue with Google again");
    }
}
