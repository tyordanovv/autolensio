package com.autolendio.autolendio_analytics.application.dto.govdata;

/**
 * A car model's used first registrations over the latest three months against the three before.
 * {@code changePct} is null when the earlier window is too small to make a percentage meaningful.
 */
public record ModelMoverView(
        String make,
        String model,
        long usedRecent3,
        long usedPrior3,
        Integer changePct,
        long usedLast12
) {
}
