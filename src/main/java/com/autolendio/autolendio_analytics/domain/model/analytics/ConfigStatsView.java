package com.autolendio.autolendio_analytics.domain.model.analytics;

import com.autolendio.autolendio_analytics.application.service.analytics.ConfigStatsFactory;
import java.math.BigDecimal;

/**
 * Canonical statistics block for one car configuration (any slice: whole filter scope,
 * dashboard row, fuel/gearbox group).
 * <p>
 * Invariants (enforced by {@code ConfigStatsFactory} — always build through it):
 * <ul>
 *   <li>days-to-sell (dts) fields come from SOLD listings only, delisted in the last
 *       90 days, with listing lifetime ≥ 2 days; median + p25/p75, never mean</li>
 *   <li>{@code dtsConfidence == RED} ⇒ {@code dtsMedian}/{@code dtsP25}/{@code dtsP75}
 *       are null while counts and the confidence enum stay populated</li>
 *   <li>price percentiles come from SOLD prices; {@code askingMedian} is context from
 *       ACTIVE listings and never feeds velocity</li>
 *   <li>{@code askingGapPct} = rounded percent difference between askingMedian and
 *       priceMedian; null when either side is missing or price confidence is RED</li>
 *   <li>{@code staleSharePct} is the share of ACTIVE listings that have been up longer than
 *       {@code staleAfterDays} — the counterweight to the dts fields, which only ever see
 *       cars that sold; null below {@code analytics.aging.min-sample-size} active listings</li>
 * </ul>
 */
public record ConfigStatsView(
        long soldCount,
        long activeCount,
        Integer dtsMedian,        // null when dtsConfidence == RED
        Integer dtsP25,           // null when dtsConfidence == RED
        Integer dtsP75,           // null when dtsConfidence == RED
        Confidence dtsConfidence,
        BigDecimal priceP25,      // from SOLD prices
        BigDecimal priceMedian,
        BigDecimal priceP75,
        BigDecimal askingMedian,  // median asking price of ACTIVE listings, context only; nullable
        Integer askingGapPct,     // null when either median missing or priceConfidence == RED
        Confidence priceConfidence,
        Integer staleSharePct, // % of ACTIVE listings up longer than staleAfterDays; nullable
        int staleAfterDays     // the threshold behind staleSharePct, so a caller can label it
) {}
