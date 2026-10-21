package com.autolendio.autolendio_analytics.application.dto.govdata;

import com.autolendio.autolendio_analytics.domain.model.govdata.DepthTier;
import com.autolendio.autolendio_analytics.domain.model.govdata.ImportTrend;
import com.autolendio.autolendio_analytics.domain.model.govdata.MarketSignal;
import com.autolendio.autolendio_analytics.domain.model.govdata.SignalConfidence;
import com.autolendio.autolendio_analytics.domain.model.govdata.SignalExclusion;

import java.time.LocalDate;

/**
 * One catalog model in one market-signal run: its national imports, mobile.bg liquidity, supply cover and
 * signal. Every model with listings gets one, signalled or not; {@code exclusion} says why cover is null.
 *
 * @param importTrendPct  market-relative: (1 + model change) / (1 + national change) − 1, in percent; null
 *                        below the volume where the change is more than noise
 * @param mdsDays         null when nothing sold in the 90-day window
 * @param signal28dAgo    what the same rules said with liquidity reconstructed four weeks earlier
 */
public record ModelSignalView(
        String make,
        String model,
        long usedImports12m,
        long usedImportsPrev12m,
        Double importTrendPct,
        ImportTrend importTrend,
        int activeCount,
        int sold90d,
        Double str90Pct,
        Double p30Pct,
        Double p30SePct,
        Integer mdsDays,
        Double stale90Pct,
        Double supplyCoverMonths,
        DepthTier depthTier,
        MarketSignal signal,
        SignalConfidence confidence,
        MarketSignal signal28dAgo,
        SignalExclusion exclusion,
        Integer scopeFloorYear,
        LocalDate coverageStart
) {
}
