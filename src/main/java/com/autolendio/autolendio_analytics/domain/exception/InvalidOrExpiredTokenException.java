package com.autolendio.autolendio_analytics.domain.exception;

public class InvalidOrExpiredTokenException extends DomainException {
    public InvalidOrExpiredTokenException() {
        super("Password reset token is invalid or has expired");
    }
}
