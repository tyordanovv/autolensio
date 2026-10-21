package com.autolendio.autolendio_analytics.domain.model.govdata;

/**
 * What "Пазарни сигнали" says about one car model. Statistical context for a dealer's stocking decision,
 * never a recommendation: every surface showing one carries the no-liability disclaimer.
 */
public enum MarketSignal {
    /** Heavily imported, thin supply on mobile.bg and sells faster than the market. */
    STOCK,
    /** Stock piles up: months of supply at the current sales rate, or saturated and mostly stale. */
    AVOID,
    /** Sells fast, but national volume is small: single cars, not series. */
    NICHE,
    /** Imports rising well above the market while listings already sell slowly. */
    WATCH
}
