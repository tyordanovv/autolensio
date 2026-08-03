package com.autolendio.autolendio_analytics.application.service.analytics;

import com.autolendio.autolendio_analytics.application.dto.model.MileageVelocityView;
import com.autolendio.autolendio_analytics.application.dto.model.ModelAnalyticsQuery;
import com.autolendio.autolendio_analytics.application.dto.model.ModelAnalyticsView;
import com.autolendio.autolendio_analytics.application.dto.model.PriceVelocityView;
import com.autolendio.autolendio_analytics.domain.exception.analytics.UsageLimitExceededException;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.CarOfferModelAnalyticsQueryPort;
import com.autolendio.autolendio_analytics.domain.model.auth.UserSubscriptionPlan;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Slf4j
public class ModelAnalyticsQueryService {

    private final CarOfferModelAnalyticsQueryPort analyticsQueryPort;
    private final SoldCarAnalyticsCalculator calculator;
    private final UsageTrackingService usageTrackingService;

    /**
     * Whether a plan's monthly quota actually blocks a query, as opposed to only being measured.
     * Off during the free pilot: usage is recorded so we can see who uses what, but nobody is
     * locked out before there is a way to pay for a bigger plan. Flip on with the billing work.
     */
    private final boolean quotaEnforced;

    public ModelAnalyticsQueryService(
            CarOfferModelAnalyticsQueryPort analyticsQueryPort,
            SoldCarAnalyticsCalculator calculator,
            UsageTrackingService usageTrackingService,
            @Value("${analytics.usage.enforce-quota:false}") boolean quotaEnforced) {
        this.analyticsQueryPort = analyticsQueryPort;
        this.calculator = calculator;
        this.usageTrackingService = usageTrackingService;
        this.quotaEnforced = quotaEnforced;
    }

    public ModelAnalyticsView getModelAnalytics(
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

            ModelAnalyticsView view = new ModelAnalyticsView(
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

            recordUsage(userId, query);
            return view;
        } catch (Exception e) {
            log.error("Analytics query failed for user={} make={} model={}",
                    userId, query.make(), query.model(), e);
            throw new RuntimeException("Failed to execute analytics query", e);
        }
    }

    /**
     * Records the query only once it has actually produced a result — a failed query is not
     * something the user got value from, so it must not count against them.
     *
     * <p>Tracking is observational and must never break the response the user is waiting for.
     * Logged at ERROR because while {@link #quotaEnforced} is on, a silently failing tracker
     * would hand out unlimited usage.
     */
    private void recordUsage(String userId, ModelAnalyticsQuery query) {
        try {
            usageTrackingService.trackQuery(userId, query);
        } catch (Exception e) {
            log.error("Usage tracking failed for user={} make={} model={} — query itself succeeded",
                    userId, query.make(), query.model(), e);
        }
    }

    private void enforceQuota(String userId, ModelAnalyticsQuery query, UserSubscriptionPlan plan) {
        if (usageTrackingService.canUserQuery(userId, query, plan)) {
            return;
        }
        if (!quotaEnforced) {
            // Measure the demand the paid tiers would have to satisfy, without blocking a pilot user.
            log.info("User {} would have exceeded plan {} on {} — allowed (quota enforcement off)",
                    userId, plan.getPlanType(), query.getKey());
            return;
        }
        throw new UsageLimitExceededException(
                "Usage limit exceeded for plan " + plan.getPlanType()
        );
    }
}
