package com.autolendio.autolendio_analytics.application.dto.dashboard;

import java.math.BigDecimal;

public record PriceDistributionView(
        String make,
        String model,
        String computedGeneration,
        BigDecimal p25,
        BigDecimal median,
        BigDecimal p75
) {}