package com.autolendio.autolendio_analytics.domain.exception;

public class EmailNotVerifiedException extends DomainException {
    public EmailNotVerifiedException() {
        super("Email address not verified. Please check your inbox and verify your account.");
    }
}
