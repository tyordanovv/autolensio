package com.autolendio.autolendio_analytics.application.dto.govdata;

/** National used imports in one calendar month relative to the 12-month trend: 1.10 means 10% above it. */
public record SeasonalFactor(int month, double factor) {
}
