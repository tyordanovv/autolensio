package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.caroffer;

import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.model.FuelGearboxStatsProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.model.MileageVelocityProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.model.PriceVelocityProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.model.SoldUnitsTrendProjection;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.CarOfferAnalyticsRepository;
import com.autolendio.autolendio_analytics.application.dto.model.*;
import com.autolendio.autolendio_analytics.domain.port.out.CarOfferModelAnalyticsQueryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class CarOfferModelAnalyticsAdapter implements CarOfferModelAnalyticsQueryPort {
    private final CarOfferAnalyticsRepository repository;

    @Override
    @Cacheable(value = "fuelGearboxStats",
            key = "#filter.make + ':' + #filter.model + ':' + #filter.hashCode()",
            unless = "#result == null or #result.isEmpty()")
    public List<FuelGearboxStatsView> getFuelGearboxStats(CarOfferFilterQuery filter) {
        log.debug("Fetching fuel/gearbox stats for filter: {}", filter);
        return repository.findFuelGearboxStats(filter)
                .stream()
                .map(this::toView)
                .toList();
    }

    @Override
    @Cacheable(value = "priceVelocity",
            key = "#filter.make + ':' + #filter.model + ':' + #filter.hashCode()",
            unless = "#result == null or #result.isEmpty()")
    public List<PriceVelocityView> getVelocityByPriceBucket(CarOfferFilterQuery filter) {
        log.debug("Fetching price velocity stats for filter: {}", filter);
        return repository.findVelocityByPriceBucket(filter)
                .stream()
                .map(this::toView)
                .toList();
    }

    @Override
    @Cacheable(value = "mileageVelocity",
            key = "#filter.make + ':' + #filter.model + ':' + #filter.hashCode()",
            unless = "#result == null or #result.isEmpty()")
    public List<MileageVelocityView> getVelocityByMileage(CarOfferFilterQuery filter) {
        log.debug("Fetching mileage velocity stats for filter: {}", filter);
        return repository.findVelocityByMileage(filter)
                .stream()
                .map(this::toView)
                .toList();
    }

    @Override
    @Cacheable(value = "soldUnitsTrend",
            key = "#filter.make + ':' + #filter.model + ':' + #filter.hashCode()",
            unless = "#result == null or #result.isEmpty()")
    public List<SoldUnitsTrendView> getSoldUnitsTrend(CarOfferFilterQuery filter) {
        log.debug("Fetching sold units trend for filter: {}", filter);
        return repository.findSoldUnitsTrend(filter)
                .stream()
                .map(this::toView)
                .toList();
    }

    private FuelGearboxStatsView toView(FuelGearboxStatsProjection  projection) {
        return new  FuelGearboxStatsView(
                projection.getFuelType(),
                projection.getGearbox(),
                projection.getListingsCount(),
                projection.getAvgPrice(),
                projection.getAvgDaysOnMarket()
        );
    }

    public PriceVelocityView toView(PriceVelocityProjection projection) {
        return new PriceVelocityView(
                projection.getPriceBucket(),
                projection.getSoldUnits(),
                projection.getAvgDaysToSell()
        );
    }

    public MileageVelocityView toView(MileageVelocityProjection projection) {
        return new MileageVelocityView(
                projection.getMileageRange(),
                projection.getSoldUnits(),
                projection.getAvgDaysToSell()
        );
    }

    public SoldUnitsTrendView toView(SoldUnitsTrendProjection projection) {
        return new SoldUnitsTrendView(
                projection.getDate(),
                projection.getSoldUnits()
        );
    }
}
