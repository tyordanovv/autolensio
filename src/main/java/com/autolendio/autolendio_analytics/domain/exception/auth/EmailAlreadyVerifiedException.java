package com.autolendio.autolendio_analytics.domain.exception.auth;

import com.autolendio.autolendio_analytics.domain.exception.DomainException;

/**
 * A verification link that was already used, for an account that is verified. Distinct from an
 * invalid token so the app can say "you're already in — sign in" instead of "verification
 * failed": people click the link in the email twice, or open it on a second device.
 */
public class EmailAlreadyVerifiedException extends DomainException {
    public EmailAlreadyVerifiedException() {
        super("Email is already verified");
    }
}
