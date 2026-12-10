package com.autolendio.autolendio_analytics.application.service.govdata;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Thresholds behind "Пазарни сигнали" ({@code analytics.market-signals.*}). The defaults are the rules agreed
 * after the 2026-07 research (HANDOFF.md, report C); application.yml documents why each value is what it is.
 *
 * @param minImports            used imports per 12 months below which the count is noise (CV > 10%)
 * @param stockMinImports       STOCK needs at least this many; also the floor for showing an import trend
 * @param minTrendBase          the previous 12 months need at least this many for a trend
 * @param minActive             live listings needed for supply cover
 * @param minCoverageDays       a model scraped for less than this gets no signal
 * @param maxScopeFloorYear     an {@code ot-YYYY} scrape floor at or below this still counts as full scope
 * @param thinCoverMonths       supply cover up to this is THIN, and STOCK needs it in every import window
 * @param saturatedCoverMonths  above this is SATURATED
 * @param avoidMdsDays          AVOID at or above this many days of supply
 * @param avoidStalePct         or when SATURATED and at least this share of listings is over 90 days old
 * @param watchTrendPct         WATCH needs imports rising at least this much faster than the market
 * @param watchMdsFactor        while days of supply are at least this multiple of the market median
 * @param highMinSample         HIGH confidence needs this many sold and this many live listings
 * @param stabilityLookbackDays HIGH also needs the same signal with liquidity reconstructed this many days back
 */
@ConfigurationProperties(prefix = "analytics.market-signals")
public record MarketSignalPolicy(
        int minImports,
        int stockMinImports,
        int minTrendBase,
        int minActive,
        int minCoverageDays,
        int maxScopeFloorYear,
        double thinCoverMonths,
        double saturatedCoverMonths,
        double avoidMdsDays,
        double avoidStalePct,
        double watchTrendPct,
        double watchMdsFactor,
        int highMinSample,
        int stabilityLookbackDays
) {

    public static MarketSignalPolicy defaults() {
        return new MarketSignalPolicy(120, 300, 100, 30, 120, 2005, 4, 7, 150, 60, 10, 1.25, 100, 28);
    }
}
