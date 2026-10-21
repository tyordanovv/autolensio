package com.autolendio.autolendio_analytics.domain.model.govdata;

/**
 * A model's used imports over the last 12 months against the 12 before, relative to the national change.
 * UP/DOWN only beyond the counting noise for the model's volume; everything inside it is STABLE.
 */
public enum ImportTrend {
    UP,
    DOWN,
    STABLE
}
