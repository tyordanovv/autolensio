package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.caroffer;

import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.CarOfferAnalyticsRepository;
import com.autolendio.autolendio_analytics.application.dto.dashboard.DashboardOverviewRow;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.CarOfferDashboardAnalyticsQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class CarOfferDashboardAnalyticsAdapter implements CarOfferDashboardAnalyticsQueryPort {

    private final CarOfferAnalyticsRepository repository;

    @Value("${analytics.aging.stale-after-days:90}")
    private int staleAfterDays;

    @Override
    public List<DashboardOverviewRow> getDashboardOverview() {
        return repository.findDashboardOverview(staleAfterDays)
                .stream()
                .map(p -> new DashboardOverviewRow(
                        p.getMake(),
                        p.getModel(),
                        p.getComputedGeneration(),
                        p.getActiveCount() != null ? p.getActiveCount() : 0L,
                        p.getSoldCount() != null ? p.getSoldCount() : 0L,
                        roundToDays(p.getDtsMedian()),
                        roundToDays(p.getDtsP25()),
                        roundToDays(p.getDtsP75()),
                        p.getPriceP25(),
                        p.getPriceMedian(),
                        p.getPriceP75(),
                        p.getAskingMedian(),
                        p.getStaleSharePct()
                ))
                .toList();
    }

    private static Integer roundToDays(Double interpolatedDays) {
        return interpolatedDays != null ? (int) Math.round(interpolatedDays) : null;
    }
}
