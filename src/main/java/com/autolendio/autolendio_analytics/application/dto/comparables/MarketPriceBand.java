package com.autolendio.autolendio_analytics.application.dto.comparables;

import java.math.BigDecimal;

/**
 * The p25/median/p75 price band shown in a consumer report, plus what it was derived
 * from — the report must tell the reader when the numbers rest on current listings
 * rather than recorded sales.
 */
public record MarketPriceBand(
        BigDecimal low,
        BigDecimal mid,
        BigDecimal high,
        Source source
) {

    public enum Source {
        /** Enough recorded sales, consistent with asking prices — the band is sold prices. */
        SOLD,
        /** Sold prices only, but from a thin sample (no actives to cross-check or pool). */
        SOLD_THIN,
        /**
         * Sold data was thin or contradicted asking prices, so the band leans on active
         * asking prices reduced by the typical negotiation discount (pooled with any
         * sold prices that were consistent with them).
         */
        LISTING_ANCHORED
    }

    /** True when the report should carry the "ориентировъчна оценка" caution note. */
    public boolean lowCertainty() {
        return source != Source.SOLD;
    }
}
