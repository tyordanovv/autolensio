package com.autolendio.autolendio_analytics.application.dto.model;

/**
 * The bucket (price range or mileage range) where cars sell fastest — the
 * "коли на 8–10k се продават най-бързо" headline. Only produced from buckets at or
 * above the velocity sample threshold; callers receive null when no bucket qualifies.
 */
public record SweetSpotView(
        String bucket,
        int dtsMedian,
        long soldUnits
) {}
