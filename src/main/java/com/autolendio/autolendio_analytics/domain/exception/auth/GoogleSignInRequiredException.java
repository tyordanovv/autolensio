package com.autolendio.autolendio_analytics.domain.exception.auth;

/** A password login against an account that was created through Google and has no password. */
public class GoogleSignInRequiredException extends AuthenticationException {
    public GoogleSignInRequiredException() {
        super("This account signs in with Google");
    }
}
