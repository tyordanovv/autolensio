package com.autolendio.autolendio_analytics.application.service.analytics;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.CarModelAnalyticsResponse;
import com.autolendio.autolendio_analytics.application.dto.model.MileageVelocityView;
import com.autolendio.autolendio_analytics.application.dto.model.ModelAnalyticsQuery;
import com.autolendio.autolendio_analytics.application.dto.model.PriceVelocityView;
import com.autolendio.autolendio_analytics.domain.exception.analytics.UsageLimitExceededException;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.CarOfferModelAnalyticsQueryPort;
import com.autolendio.autolendio_analytics.domain.model.auth.UserSubscriptionPlan;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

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
            var soldOffers = analyticsQueryPort.findSoldOffers(filter);
            var activeOffers = analyticsQueryPort.findActiveOffers(filter);

            List<PriceVelocityView> velocityByPrice = calculator.velocityByPriceBucket(soldOffers);
            List<MileageVelocityView> velocityByMileage = calculator.velocityByMileage(soldOffers);

            return new CarModelAnalyticsResponse(
                    query.make(),
                    query.model(),
                    query.generation(),
                    query.minYear(),
                    query.maxYear(),
                    calculator.overallStats(soldOffers, activeOffers),
                    calculator.priceSweetSpot(velocityByPrice),
                    calculator.mileageSweetSpot(velocityByMileage),
                    calculator.fuelGearboxStats(soldOffers, activeOffers),
                    velocityByPrice,
                    velocityByMileage,
                    calculator.soldUnitsWeeklyTrend(soldOffers)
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
