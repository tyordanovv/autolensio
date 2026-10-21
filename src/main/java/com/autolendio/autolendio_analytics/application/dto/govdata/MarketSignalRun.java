package com.autolendio.autolendio_analytics.application.dto.govdata;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * One computation of market signals and everything it compared against. Written once, never updated: the
 * history of runs is the track record of what was signalled when.
 *
 * @param importsFrom    first month of the 12-month МВР window
 * @param importsTo      last month of it: the latest ingested month, never later than the month before as-of
 * @param marketP30Pct   median P30 across models with enough listings: what STOCK and NICHE must beat
 * @param medianMdsDays  median months-of-supply (days) across the same models
 */
public record MarketSignalRun(
        Long id,
        LocalDate asOf,
        LocalDate importsFrom,
        LocalDate importsTo,
        Double marketP30Pct,
        Integer medianMdsDays,
        long nationalUsed12m,
        Double nationalTrendPct,
        int modelsEvaluated,
        String trigger,
        MarketTrendsView trends,
        Instant computedAt,
        List<ModelSignalView> models
) {
}
