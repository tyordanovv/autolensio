package com.autolendio.autolendio_analytics.domain.model.govdata;

/**
 * HIGH needs the same signal when liquidity is reconstructed four weeks earlier, a large sample on both
 * sides, and (for the speed-based signals) a P30 whose lower bound still beats the market. A signal that
 * fails any of those is MEDIUM; there is no LOW, because a signal that weak is not shown at all.
 */
public enum SignalConfidence {
    HIGH,
    MEDIUM
}
