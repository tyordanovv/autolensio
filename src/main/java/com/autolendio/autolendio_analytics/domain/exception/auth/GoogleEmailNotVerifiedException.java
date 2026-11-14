package com.autolendio.autolendio_analytics.domain.exception.auth;

/**
 * A genuine Google token whose email Google has not verified (possible for Google accounts created
 * on a non-Gmail address). Its own type so the dealer is told why, instead of a generic failure.
 */
public class GoogleEmailNotVerifiedException extends InvalidGoogleTokenException {
    public GoogleEmailNotVerifiedException() {
        super("Google has not verified this email address");
    }
}
