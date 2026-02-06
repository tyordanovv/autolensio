package com.autolendio.autolendio_analytics.application.service;

import com.autolendio.autolendio_analytics.application.dto.dashboard.Activity90dView;
import com.autolendio.autolendio_analytics.application.dto.dashboard.PriceDistributionView;
import com.autolendio.autolendio_analytics.application.dto.dashboard.SoldPerformanceView;
import com.autolendio.autolendio_analytics.application.dto.model.InventoryTrapView;
import com.autolendio.autolendio_analytics.application.port.out.CarOfferDashboardAnalyticsQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardQueryService {

    private final CarOfferDashboardAnalyticsQueryPort analyticsQueryPort;

    public List<SoldPerformanceView> getSoldPerformance() {
        return analyticsQueryPort.getSoldPerformance();
    }

    public List<Activity90dView> getActivityLast90Days() {
        return analyticsQueryPort.getActivityLast90Days();
    }

    public List<PriceDistributionView> getPriceDistribution() {
        return analyticsQueryPort.getPriceDistribution();
    }

    public List<InventoryTrapView> getInventoryTrap() {
        return analyticsQueryPort.getInventoryTraps();
    }
}