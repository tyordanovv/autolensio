package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.caroffer;

import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.CarOfferAnalyticsRepository;
import com.autolendio.autolendio_analytics.application.dto.dashboard.Activity90dView;
import com.autolendio.autolendio_analytics.application.dto.dashboard.PriceDistributionView;
import com.autolendio.autolendio_analytics.application.dto.dashboard.SoldPerformanceView;
import com.autolendio.autolendio_analytics.application.dto.model.InventoryTrapView;
import com.autolendio.autolendio_analytics.domain.port.out.CarOfferDashboardAnalyticsQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class CarOfferDashboardAnalyticsAdapter implements CarOfferDashboardAnalyticsQueryPort {

    private final CarOfferAnalyticsRepository repository;

    @Override
    public List<SoldPerformanceView> getSoldPerformance() {
        return repository.findSoldPerformance()
                .stream()
                .map(p -> new SoldPerformanceView(
                        p.getMake(),
                        p.getModel(),
                        p.getComputedGeneration(),
                        p.getSoldUnits(),
                        p.getAvgDaysToSell()
                ))
                .toList();
    }

    @Override
    public List<Activity90dView> getActivityLast90Days() {
        return repository.findActivityLast90Days()
                .stream()
                .map(p -> new Activity90dView(
                        p.getMake(),
                        p.getModel(),
                        p.getComputedGeneration(),
                        p.getActive(),
                        p.getSoldLast90d()
                ))
                .toList();
    }

    @Override
    public List<PriceDistributionView> getPriceDistribution() {
        return repository.findPriceDistribution()
                .stream()
                .map(p -> new PriceDistributionView(
                        p.getMake(),
                        p.getModel(),
                        p.getComputedGeneration(),
                        p.getP25(),
                        p.getMedian(),
                        p.getP75()
                ))
                .toList();
    }

    @Override
    public List<InventoryTrapView> getInventoryTraps() {
        return repository.findInventoryTraps()
                .stream()
                .map(v -> new InventoryTrapView(
                        v.getMake(),
                        v.getModel(),
                        v.getComputedGeneration(),
                        v.getActive(),
                        v.getAvgDaysToSell()
                ))
                .toList();
    }
}
