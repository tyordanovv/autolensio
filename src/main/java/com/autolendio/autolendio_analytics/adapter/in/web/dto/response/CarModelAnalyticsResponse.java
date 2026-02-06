package com.autolendio.autolendio_analytics.adapter.in.web.dto.response;

import com.autolendio.autolendio_analytics.application.dto.model.*;

import java.util.List;

public record CarModelAnalyticsResponse(
        String make,
        String model,
        String computedGeneration,
        Integer startYear,
        Integer endYear,
        List<FuelGearboxStatsView> fuelGearboxStats,
        List<PriceVelocityView> velocityByPrice,
        List<MileageVelocityView> velocityByMileage,
        List<SoldUnitsTrendView> soldUnitsTrend
) {}