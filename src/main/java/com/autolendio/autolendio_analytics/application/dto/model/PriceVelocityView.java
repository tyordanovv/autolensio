package com.autolendio.autolendio_analytics.application.dto.model;

import com.autolendio.autolendio_analytics.domain.model.analytics.Confidence;

/**
 * Days-to-sell per price bucket, sold listings only.
 * {@code dtsMedian} is null when confidence is RED (bucket below sample threshold).
 */
public record PriceVelocityView(
        String priceBucket,
        long soldUnits,
        Integer dtsMedian,
        Confidence confidence
) {}
