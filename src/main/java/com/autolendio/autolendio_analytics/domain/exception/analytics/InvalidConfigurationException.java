package com.autolendio.autolendio_analytics.domain.exception.analytics;

import com.autolendio.autolendio_analytics.domain.exception.DomainException;

public class InvalidConfigurationException extends DomainException {
    public InvalidConfigurationException(String message) {
        super(message);
    }
}