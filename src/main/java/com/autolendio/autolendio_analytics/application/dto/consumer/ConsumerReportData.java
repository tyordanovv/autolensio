package com.autolendio.autolendio_analytics.application.dto.consumer;

import com.autolendio.autolendio_analytics.application.dto.model.CarOfferFilterQuery;
import com.autolendio.autolendio_analytics.domain.model.analytics.ConfigStatsView;

/**
 * Everything the report email needs, resolved by {@code ConsumerValuationService}:
 * the accepted slice of the search ladder, the whole-generation context, and the
 * price band derived for that slice.
 */
public record ConsumerReportData(
        ConfigStatsView sliceStats,     // stats of the accepted ladder rung
        ConfigStatsView modelStats,     // whole-generation market context
        ConsumerPriceBand band,         // null => not enough data anywhere, even generation-wide
        Scope scope,
        CarOfferFilterQuery sliceFilter // filter of the accepted rung (year bounds feed the scope note)
) {

    /** Which ladder rung produced {@code sliceStats} — drives the single scope note in the email. */
    public enum Scope {
        /** Full spec matched (including the entered PS band when one was given). */
        SPEC,
        /** PS was entered but its band was too thin — stats cover all power variants. */
        PS_RELAXED,
        /** Year window widened (±2 within the generation's bounds) to find enough cars. */
        YEAR_WIDENED,
        /** Whole generation — the spec slices were all too thin. */
        GENERATION
    }
}
