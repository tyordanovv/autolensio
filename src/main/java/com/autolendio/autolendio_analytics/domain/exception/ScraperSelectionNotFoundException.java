package com.autolendio.autolendio_analytics.domain.exception;

/** No active scrape endpoint matches the requested make/model selection. */
public class ScraperSelectionNotFoundException extends DomainException {

    public ScraperSelectionNotFoundException(String message) {
        super(message);
    }
}
