package com.autolendio.autolendio_analytics.application.port.out;

import com.autolendio.autolendio_analytics.application.dto.dashboard.Activity90dView;
import com.autolendio.autolendio_analytics.application.dto.dashboard.PriceDistributionView;
import com.autolendio.autolendio_analytics.application.dto.dashboard.SoldPerformanceView;
import com.autolendio.autolendio_analytics.application.dto.model.InventoryTrapView;

import java.util.List;

public interface CarOfferDashboardAnalyticsQueryPort {

    List<SoldPerformanceView> getSoldPerformance();

    List<Activity90dView> getActivityLast90Days();

    List<PriceDistributionView> getPriceDistribution();

    List<InventoryTrapView> getInventoryTraps();
}