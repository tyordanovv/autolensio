package com.autolendio.autolendio_analytics.domain.exception;

public class InvalidCurrentPasswordException extends DomainException {
    public InvalidCurrentPasswordException() {
        super("Current password is incorrect");
    }
}
