package com.autolendio.autolendio_analytics.application.dto.govdata;

import java.time.LocalDate;

/**
 * A model's mobile.bg liquidity on one as-of date, on the research definitions (04-data-findings).
 *
 * @param str90Pct    sold in 90 days ÷ (sold in 90 days + live), or null with neither
 * @param p30Pct      Kaplan–Meier P(sold within 30 days), left-truncated at coverage start
 * @param p30SePct    Greenwood standard error of {@code p30Pct}, in percentage points
 * @param mdsDays     months-of-supply in days: live listings ÷ (sold in 90 days / 90). Infinite with no sales.
 * @param stale90Pct  share of live listings up for more than 90 days, or null with none live
 */
public record ModelLiquidity(String make, String model, int sold90, int active, Double str90Pct,
                             double p30Pct, double p30SePct, double mdsDays, Double stale90Pct,
                             LocalDate coverageStart) {
}
