package com.autolendio.autolendio_analytics.domain.port.out.auth;

import com.autolendio.autolendio_analytics.domain.exception.auth.GoogleSignupExpiredException;
import com.autolendio.autolendio_analytics.domain.model.auth.GoogleIdentity;

/**
 * Carries a verified Google identity from the sign-in step to the registration step without
 * storing anything server side. A signup token must never be accepted as a session token.
 */
public interface GoogleSignupTokenPort {

    String issue(GoogleIdentity identity);

    /** @throws GoogleSignupExpiredException when the token is invalid or expired */
    GoogleIdentity parse(String signupToken);
}
