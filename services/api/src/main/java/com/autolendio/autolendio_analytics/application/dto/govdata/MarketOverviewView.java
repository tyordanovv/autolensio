package com.autolendio.autolendio_analytics.application.dto.govdata;

import java.time.LocalDate;
import java.util.List;

/**
 * National picture from МВР first registrations: the monthly trend, the age of cars entering the fleet,
 * and the car models moving most. Movers only cover models mapped to our catalog.
 */
public record MarketOverviewView(
        LocalDate latestMonth,
        MonthPoint latest,
        List<MonthPoint> months,
        List<ShareView> ageAtRegistration,
        List<ModelMoverView> topModels,
        List<ModelMoverView> risers,
        List<ModelMoverView> fallers,
        FleetContextView fleet,
        String source
) {
}
