package com.autolendio.autolendio_analytics.application.dto.govdata;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * The "Пазарни сигнали" screen: the latest run's signalled models by kind, strongest first, plus national
 * trends. {@code asOf} is null (and every list empty) until the first run exists.
 */
public record MarketSignalsView(
        LocalDate asOf,
        Instant computedAt,
        LocalDate importsFrom,
        LocalDate importsTo,
        Double marketP30Pct,
        Integer medianMdsDays,
        List<ModelSignalView> stock,
        List<ModelSignalView> avoid,
        List<ModelSignalView> niche,
        List<ModelSignalView> watch,
        MarketTrendsView trends,
        String source
) {
}
