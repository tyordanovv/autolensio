package com.autolendio.autolendio_analytics.domain.model.admin;

/** Which monthly campaign a draft belongs to. One draft per kind per month. */
public enum CampaignKind {
    /** Fastest-selling and most-stale generation of the month just ended, drafted on the 1st. */
    MARKET_MOVERS,
    /** "Пазарни сигнали": the STOCK / AVOID models of the latest market-signal run, drafted after the run. */
    MARKET_SIGNALS
}
