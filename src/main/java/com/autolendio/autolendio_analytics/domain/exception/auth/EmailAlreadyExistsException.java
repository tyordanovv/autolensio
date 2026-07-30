package com.autolendio.autolendio_analytics.domain.exception.auth;

import com.autolendio.autolendio_analytics.domain.exception.DomainException;

public class EmailAlreadyExistsException extends DomainException {
    private static final String ERR_MSG = "Email already registered: %s";

    public EmailAlreadyExistsException(String email) {
        super(String.format(ERR_MSG, email));
    }
}
