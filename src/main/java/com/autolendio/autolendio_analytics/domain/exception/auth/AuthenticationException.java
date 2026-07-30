package com.autolendio.autolendio_analytics.domain.exception.auth;

import com.autolendio.autolendio_analytics.domain.exception.DomainException;

public class AuthenticationException extends DomainException {
    public AuthenticationException(String message) {
        super(message);
    }
}
