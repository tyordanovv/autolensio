package com.autolendio.autolendio_analytics.application.service;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.CarModelAnalyticsResponse;
import com.autolendio.autolendio_analytics.application.dto.model.ModelAnalyticsQuery;
import com.autolendio.autolendio_analytics.domain.exception.UsageLimitExceededException;
import com.autolendio.autolendio_analytics.domain.port.out.CarOfferModelAnalyticsQueryPort;
import com.autolendio.autolendio_analytics.domain.model.UserSubscriptionPlan;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class ModelAnalyticsQueryService {

    private final CarOfferModelAnalyticsQueryPort analyticsQueryPort;
    private final SoldCarAnalyticsCalculator calculator;
    private final UsageTrackingService usageTrackingService;

    public CarModelAnalyticsResponse getModelAnalytics(
            String userId,
            ModelAnalyticsQuery query,
            UserSubscriptionPlan plan
    ) {
        enforceQuota(userId, query, plan);

        var filter = query.toCarOfferFilterQuery();

        try {
            var rawOffers = analyticsQueryPort.findSoldOffers(filter);

            return new CarModelAnalyticsResponse(
                    query.make(),
                    query.model(),
                    query.generation(),
                    query.minYear(),
                    query.maxYear(),
                    calculator.fuelGearboxStats(rawOffers),
                    calculator.velocityByPriceBucket(rawOffers),
                    calculator.velocityByMileage(rawOffers),
                    calculator.soldUnitsTrend(rawOffers)
            );
        } catch (Exception e) {
            log.error("Analytics query failed for user={} make={} model={}",
                    userId, query.make(), query.model(), e);
            throw new RuntimeException("Failed to execute analytics query", e);
        }
    }

    private void enforceQuota(String userId, ModelAnalyticsQuery query, UserSubscriptionPlan plan) {
        if (!usageTrackingService.canUserQuery(userId, query, plan)) {
            throw new UsageLimitExceededException(
                    "Usage limit exceeded for plan " + plan.getPlanType()
            );
        }
    }
}
