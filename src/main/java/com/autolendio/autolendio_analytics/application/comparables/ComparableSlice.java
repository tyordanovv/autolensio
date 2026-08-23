package com.autolendio.autolendio_analytics.application.comparables;

import com.autolendio.autolendio_analytics.application.dto.model.ActiveCarRaw;
import com.autolendio.autolendio_analytics.application.dto.model.CarOfferFilterQuery;
import com.autolendio.autolendio_analytics.application.dto.model.SoldCarRaw;
import com.autolendio.autolendio_analytics.domain.model.analytics.Confidence;
import com.autolendio.autolendio_analytics.domain.model.analytics.ConfigStatsView;

import java.math.BigDecimal;
import java.util.List;

/**
 * One evaluated filter scope: the filter itself, the raw rows behind it, and the
 * factory-built stats. The filter is carried out of the resolver on purpose — callers
 * need it to reproduce the exact same scope elsewhere (a deep link into the analytics
 * page, a scope note in an email), and rebuilding it from the scope enum alone would
 * drift the moment the ladder changes.
 */
public record ComparableSlice(
        ComparableScope scope,
        CarOfferFilterQuery filter,
        List<SoldCarRaw> sold,
        List<ActiveCarRaw> active,
        ConfigStatsView stats
) {

    /**
     * A rung is usable once its price confidence clears RED (sold + active at or above the
     * configured threshold) — it can then support either a sold band or a listing-anchored
     * one. A sold price median alone is deliberately not required.
     */
    public boolean hasPriceSignal() {
        return stats.priceConfidence() != Confidence.RED;
    }

    public List<BigDecimal> soldPrices() {
        return sold.stream().map(SoldCarRaw::lastPrice).toList();
    }

    public List<BigDecimal> askingPrices() {
        return active.stream().map(ActiveCarRaw::lastPrice).toList();
    }
}
