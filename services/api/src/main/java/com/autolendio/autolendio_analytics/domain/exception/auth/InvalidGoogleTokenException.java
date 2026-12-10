package com.autolendio.autolendio_analytics.domain.exception.auth;

import com.autolendio.autolendio_analytics.domain.exception.DomainException;

/**
 * The Google ID token failed verification: bad signature, wrong audience or issuer, expired, or an
 * email Google has not verified.
 */
public class InvalidGoogleTokenException extends DomainException {
    public InvalidGoogleTokenException(String message) {
        super(message);
    }
}
