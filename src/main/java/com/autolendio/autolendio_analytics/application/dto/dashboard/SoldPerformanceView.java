package com.autolendio.autolendio_analytics.application.dto.dashboard;

public record SoldPerformanceView(
        String make,
        String model,
        String computedGeneration,
        long soldUnits,
        int avgDaysToSell
) {}
