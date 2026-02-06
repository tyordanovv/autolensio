package com.autolendio.autolendio_analytics.adapter.in.web.dto.response;

import com.autolendio.autolendio_analytics.application.dto.dashboard.Activity90dView;
import com.autolendio.autolendio_analytics.application.dto.dashboard.PriceDistributionView;
import com.autolendio.autolendio_analytics.application.dto.dashboard.SoldPerformanceView;

import java.util.List;

public record DashboardResponse(
        List<SoldPerformanceView> soldPerformanceViews,
        List<Activity90dView> activity90dViews,
        List<PriceDistributionView> priceDistributionViews
) {}
