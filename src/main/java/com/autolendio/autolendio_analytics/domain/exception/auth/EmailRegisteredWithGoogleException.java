package com.autolendio.autolendio_analytics.domain.exception.auth;

/**
 * Password registration for an email whose account already signs in with Google. A subtype of
 * {@link EmailAlreadyExistsException}, so callers that only care about "taken" still catch it.
 */
public class EmailRegisteredWithGoogleException extends EmailAlreadyExistsException {
    public EmailRegisteredWithGoogleException(String email) {
        super(email);
    }
}
