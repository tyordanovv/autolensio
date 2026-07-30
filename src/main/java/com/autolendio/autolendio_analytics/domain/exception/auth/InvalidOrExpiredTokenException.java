package com.autolendio.autolendio_analytics.domain.exception.auth;

import com.autolendio.autolendio_analytics.domain.exception.DomainException;

public class InvalidOrExpiredTokenException extends DomainException {
    public InvalidOrExpiredTokenException() {
        super("Password reset token is invalid or has expired");
    }
}
