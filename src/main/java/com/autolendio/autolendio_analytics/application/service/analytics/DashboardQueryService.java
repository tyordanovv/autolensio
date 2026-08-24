package com.autolendio.autolendio_analytics.application.service.analytics;

import com.autolendio.autolendio_analytics.application.dto.dashboard.DashboardOverviewRow;
import com.autolendio.autolendio_analytics.application.dto.dashboard.DashboardRowView;
import com.autolendio.autolendio_analytics.domain.model.analytics.ConfigStatsView;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.CarOfferDashboardAnalyticsQueryPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class DashboardQueryService {

    private final CarOfferDashboardAnalyticsQueryPort analyticsQueryPort;
    private final ConfigStatsFactory statsFactory;
    private final int trapMinActive;
    private final int trapMinDtsMedian;

    public DashboardQueryService(
            CarOfferDashboardAnalyticsQueryPort analyticsQueryPort,
            ConfigStatsFactory statsFactory,
            @Value("${analytics.inventory-trap.min-active:10}") int trapMinActive,
            @Value("${analytics.inventory-trap.min-dts-median:45}") int trapMinDtsMedian) {
        this.analyticsQueryPort = analyticsQueryPort;
        this.statsFactory = statsFactory;
        this.trapMinActive = trapMinActive;
        this.trapMinDtsMedian = trapMinDtsMedian;
    }

    public List<DashboardRowView> getOverview() {
        return analyticsQueryPort.getDashboardOverview()
                .stream()
                .map(this::toRowView)
                .toList();
    }

    private DashboardRowView toRowView(DashboardOverviewRow row) {
        ConfigStatsView stats = statsFactory.build(
                row.soldCount(),
                row.activeCount(),
                row.dtsMedian(),
                row.dtsP25(),
                row.dtsP75(),
                row.priceP25(),
                row.priceMedian(),
                row.priceP75(),
                row.askingMedian(),
                row.liveDaysListedMedian(),
                row.liveDaysListedP75()
        );

        // trap flag reads the gated stats: RED velocity (dtsMedian == null) can never
        // flag a trap, because the number backing it would not be defensible
        boolean inventoryTrap = stats.activeCount() >= trapMinActive
                && stats.dtsMedian() != null
                && stats.dtsMedian() > trapMinDtsMedian;

        return new DashboardRowView(
                row.make(),
                row.model(),
                row.computedGeneration(),
                stats,
                inventoryTrap
        );
    }
}
