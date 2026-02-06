package com.autolendio.autolendio_analytics.application.dto.model;

import java.math.BigDecimal;

public record FuelGearboxStatsView(
        String fuelType,
        String gearbox,
        Long listingsCount,
        BigDecimal avgPrice,
        Double avgDaysOnMarket
) {}