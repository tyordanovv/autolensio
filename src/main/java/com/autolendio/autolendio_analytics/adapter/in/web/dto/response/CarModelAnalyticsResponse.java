package com.autolendio.autolendio_analytics.adapter.in.web.dto.response;

import com.autolendio.autolendio_analytics.application.dto.model.*;
import com.autolendio.autolendio_analytics.domain.model.analytics.ConfigStatsView;

import java.util.List;

public record CarModelAnalyticsResponse(
        String make,
        String model,
        String computedGeneration,
        Integer startYear,
        Integer endYear,
        ConfigStatsView stats,          // headline numbers for the whole filtered scope
        SweetSpotView priceSweetSpot,   // nullable: no price bucket above sample threshold
        SweetSpotView mileageSweetSpot, // nullable: no mileage bucket above sample threshold
        List<FuelGearboxStatsView> fuelGearboxStats,
        List<PriceVelocityView> velocityByPrice,
        List<MileageVelocityView> velocityByMileage,
        List<SoldUnitsWeeklyView> soldUnitsWeeklyTrend
) {}
