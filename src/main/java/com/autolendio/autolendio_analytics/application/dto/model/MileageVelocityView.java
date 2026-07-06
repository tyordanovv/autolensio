package com.autolendio.autolendio_analytics.application.dto.model;

import com.autolendio.autolendio_analytics.domain.model.analytics.Confidence;

/**
 * Days-to-sell per mileage bucket, sold listings only.
 * {@code dtsMedian} is null when confidence is RED (bucket below sample threshold).
 */
public record MileageVelocityView(
        String mileageRange,
        long soldUnits,
        Integer dtsMedian,
        Confidence confidence
) {}
