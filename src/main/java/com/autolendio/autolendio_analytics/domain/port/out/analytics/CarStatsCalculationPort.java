package com.autolendio.autolendio_analytics.domain.port.out.analytics;

import com.autolendio.autolendio_analytics.application.dto.model.ActiveCarRaw;
import com.autolendio.autolendio_analytics.application.dto.model.SoldCarRaw;
import com.autolendio.autolendio_analytics.domain.model.analytics.ConfigStatsView;

import java.util.List;

/**
 * Derives headline sold/asking stats for one filter scope. Kept as a port so callers
 * outside the analytics module (e.g. the consumer valuation flow) depend on this
 * contract rather than the concrete {@code SoldCarAnalyticsCalculator} — the analytics
 * module stays free to move behind its own service boundary later.
 */
public interface CarStatsCalculationPort {

    ConfigStatsView overallStats(List<SoldCarRaw> soldRows, List<ActiveCarRaw> activeRows);
}
