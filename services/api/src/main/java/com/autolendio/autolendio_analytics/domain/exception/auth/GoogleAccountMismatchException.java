package com.autolendio.autolendio_analytics.domain.exception.auth;

import com.autolendio.autolendio_analytics.domain.exception.DomainException;

/**
 * The email belongs to an account already linked to a different Google account, e.g. a Google
 * Workspace address that was deleted and re-created. Never re-linked silently.
 */
public class GoogleAccountMismatchException extends DomainException {
    public GoogleAccountMismatchException() {
        super("This email is linked to a different Google account");
    }
}
