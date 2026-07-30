package com.autolendio.autolendio_analytics.domain.exception.system;

import com.autolendio.autolendio_analytics.domain.exception.DomainException;

import com.autolendio.autolendio_analytics.application.dto.system.ScraperRunState;

/**
 * A scrape is already in progress. The scraper holds one global lock, shared between manual runs
 * and the nightly scheduled run (21:25, ~1.5-2h) — so this is equally what you get when you trigger
 * a manual run while the nightly is working.
 *
 * <p>Surfaced to the admin as a 409 meaning "retry later". Nothing auto-retries: a tight retry loop
 * against a two-hour run is pointless load.
 */
public class ScraperBusyException extends DomainException {

    private final transient ScraperRunState currentRun;

    public ScraperBusyException(ScraperRunState currentRun) {
        super("A scrape is already in progress. Runs are exclusive (manual and nightly share one lock) — retry once it finishes.");
        this.currentRun = currentRun;
    }

    public ScraperRunState currentRun() {
        return currentRun;
    }
}
