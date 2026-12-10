package com.autolendio.autolendio_analytics.domain.exception.analytics;

import com.autolendio.autolendio_analytics.domain.exception.DomainException;

public class UsageLimitExceededException extends RuntimeException {
    public UsageLimitExceededException(String message) {
        super(message);
    }
}