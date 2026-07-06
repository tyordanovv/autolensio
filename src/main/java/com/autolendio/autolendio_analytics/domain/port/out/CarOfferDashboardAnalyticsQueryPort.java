package com.autolendio.autolendio_analytics.domain.port.out;

import com.autolendio.autolendio_analytics.application.dto.dashboard.DashboardOverviewRow;

import java.util.List;

public interface CarOfferDashboardAnalyticsQueryPort {

    List<DashboardOverviewRow> getDashboardOverview();
}
