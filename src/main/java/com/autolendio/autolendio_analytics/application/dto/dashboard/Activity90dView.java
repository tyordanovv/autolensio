package com.autolendio.autolendio_analytics.application.dto.dashboard;

public record Activity90dView(
        String make,
        String model,
        String computedGeneration,
        long active,
        long soldLast90d
) {}