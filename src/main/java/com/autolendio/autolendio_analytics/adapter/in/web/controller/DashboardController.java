package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.application.dto.dashboard.Activity90dView;
import com.autolendio.autolendio_analytics.application.dto.dashboard.PriceDistributionView;
import com.autolendio.autolendio_analytics.application.dto.dashboard.SoldPerformanceView;
import com.autolendio.autolendio_analytics.application.service.DashboardQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardQueryService dashboardQueryService;

    @GetMapping("/sold-performance")
    public List<SoldPerformanceView> soldPerformance() {
        return dashboardQueryService.getSoldPerformance();
    }

    @GetMapping("/activity-90d")
    public List<Activity90dView> activityLast90Days() {
        return dashboardQueryService.getActivityLast90Days();
    }

    @GetMapping("/price-distribution")
    public List<PriceDistributionView> priceDistribution() {
        return dashboardQueryService.getPriceDistribution();
    }
}