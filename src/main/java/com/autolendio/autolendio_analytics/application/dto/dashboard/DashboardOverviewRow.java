package com.autolendio.autolendio_analytics.application.dto.dashboard;

import com.autolendio.autolendio_analytics.application.service.analytics.ConfigStatsFactory;
import java.math.BigDecimal;

/**
 * Raw per-(make, model, generation) aggregates from the single dashboard query,
 * before confidence gating. Not exposed over HTTP — the service maps this through
 * ConfigStatsFactory into {@link DashboardRowView}.
 */
public record DashboardOverviewRow(
        String make,
        String model,
        String computedGeneration,
        long activeCount,
        long soldCount,
        Integer dtsMedian,
        Integer dtsP25,
        Integer dtsP75,
        BigDecimal priceP25,
        BigDecimal priceMedian,
        BigDecimal priceP75,
        BigDecimal askingMedian,
        Integer liveDaysListedMedian,
        Integer liveDaysListedP75
) {}
