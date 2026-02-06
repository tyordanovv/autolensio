package com.autolendio.autolendio_analytics.application.service;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.CarModelAnalyticsResponse;
import com.autolendio.autolendio_analytics.application.dto.model.ModelAnalyticsQuery;
import com.autolendio.autolendio_analytics.application.port.out.CarOfferModelAnalyticsQueryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.concurrent.Executors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class ModelAnalyticsQueryService {

    private final CarOfferModelAnalyticsQueryPort analyticsQueryPort;

    public CarModelAnalyticsResponse getModelAnalytics(ModelAnalyticsQuery query) {
        var filter = query.toCarOfferFilterQuery();

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {

            var fuelGearbox = executor.submit(() ->
                    analyticsQueryPort.getFuelGearboxStats(filter));

            var velocityByPrice = executor.submit(() ->
                    analyticsQueryPort.getVelocityByPriceBucket(filter));

            var velocityByMileage = executor.submit(() ->
                    analyticsQueryPort.getVelocityByMileage(filter));

            var soldUnitsTrend = executor.submit(() ->
                    analyticsQueryPort.getSoldUnitsTrend(filter));

            return new CarModelAnalyticsResponse(
                    query.make(),
                    query.model(),
                    query.generation(),
                    query.minYear(),
                    query.maxYear(),
                    fuelGearbox.get(),
                    velocityByPrice.get(),
                    velocityByMileage.get(),
                    soldUnitsTrend.get()
            );
        } catch (Exception e) {
            throw new RuntimeException("Analytics query failed", e);
        }
    }
}