package com.autolendio.autolendio_analytics.application.port.out;

import com.autolendio.autolendio_analytics.application.dto.model.*;

import java.util.List;

public interface CarOfferModelAnalyticsQueryPort {

    List<FuelGearboxStatsView> getFuelGearboxStats(CarOfferFilterQuery filter);

    List<PriceVelocityView> getVelocityByPriceBucket(CarOfferFilterQuery filter);

    List<MileageVelocityView> getVelocityByMileage(CarOfferFilterQuery filter);

    List<SoldUnitsTrendView> getSoldUnitsTrend(CarOfferFilterQuery filter);
}