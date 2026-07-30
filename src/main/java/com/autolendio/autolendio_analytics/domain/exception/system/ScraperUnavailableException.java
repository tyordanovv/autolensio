package com.autolendio.autolendio_analytics.domain.exception.system;

import com.autolendio.autolendio_analytics.domain.exception.DomainException;

/**
 * We could not get the scraper to act: it is unreachable, it rejected our token, or manual runs are
 * not wired up on its side.
 *
 * <p>All of those are our misconfiguration, not the admin's mistake, so this surfaces as a 502 —
 * the admin did nothing wrong and retrying the same request will not help until someone fixes the
 * deployment.
 */
public class ScraperUnavailableException extends DomainException {

    public ScraperUnavailableException(String message) {
        super(message);
    }
}
