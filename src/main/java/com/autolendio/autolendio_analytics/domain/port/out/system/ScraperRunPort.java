package com.autolendio.autolendio_analytics.domain.port.out.system;

import com.autolendio.autolendio_analytics.application.dto.scraper.ScraperRunAccepted;
import com.autolendio.autolendio_analytics.application.dto.scraper.StartScrapeRunCommand;
import com.autolendio.autolendio_analytics.application.dto.system.ScraperRunState;

/**
 * Drives the scraper's manual run slot. Separate from {@link ScraperMetricsPort}, which only reads
 * the nightly scheduler's health.
 */
public interface ScraperRunPort {

    /**
     * Asks the scraper to start a run. Returns as soon as the selection resolves and the lock is
     * taken — the scrape itself runs in the background for up to ~2 hours.
     *
     * @throws com.autolendio.autolendio_analytics.domain.exception.system.ScraperBusyException          a run is already in progress (the lock is shared with the nightly)
     * @throws com.autolendio.autolendio_analytics.domain.exception.system.ScraperSelectionNotFoundException no active endpoint matches the selection
     * @throws com.autolendio.autolendio_analytics.domain.exception.system.ScraperUnavailableException   the scraper is unreachable, rejects us, or has manual runs disabled
     */
    ScraperRunAccepted startRun(StartScrapeRunCommand command);

    /** The current (or most recent) manual run. Never null — an unreachable scraper reports UNAVAILABLE. */
    ScraperRunState fetchRunState();
}
