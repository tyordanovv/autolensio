package com.autolendio.autolendio_analytics.domain.model.analytics;

/**
 * Sample-size confidence for a published statistic.
 * <p>
 * RED velocity confidence means the API refuses to publish days-to-sell numbers at all
 * (the dts fields are null) — thin samples must not render like thick ones.
 */
public enum Confidence {
    RED, AMBER, GREEN
}
