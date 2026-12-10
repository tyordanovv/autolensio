package com.autolendio.autolendio_analytics.application.dto.system;

import java.time.Instant;

/**
 * @param scraper   nightly-scheduler health, from the scraper's {@code /metrics}
 * @param manualRun the scraper's single run slot, from its {@code /run} — RUNNING here means no
 *                  other run can start, including the nightly
 */
public record SystemStateDto(
        ScraperState scraper,
        ScraperRunState manualRun,
        Instant serverTime
) {
}
