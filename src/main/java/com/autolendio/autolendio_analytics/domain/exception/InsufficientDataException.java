package com.autolendio.autolendio_analytics.domain.exception;

import lombok.Getter;

@Getter
public class InsufficientDataException extends DomainException {
    private final int currentSampleSize;
    private final int requiredSampleSize;

    public InsufficientDataException(String message, int currentSampleSize, int requiredSampleSize) {
        super(message);
        this.currentSampleSize = currentSampleSize;
        this.requiredSampleSize = requiredSampleSize;
    }
}