package com.autolendio.autolendio_analytics.application.service.analytics;

import com.autolendio.autolendio_analytics.application.dto.model.ModelAnalyticsQuery;
import com.autolendio.autolendio_analytics.application.dto.usage.UsageStatus;
import com.autolendio.autolendio_analytics.domain.model.analytics.UserAnalyticsUsage;
import com.autolendio.autolendio_analytics.domain.model.auth.UserSubscriptionPlan;
import com.autolendio.autolendio_analytics.domain.model.analytics.UserUsageLimit;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.UserAnalyticsUsageCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.UserAnalyticsUsageQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserSubscriptionPlanQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.UserUsageLimitCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.UserUsageLimitQueryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class UsageTrackingService {

    private final UserAnalyticsUsageQueryPort usageQueryPort;
    private final UserAnalyticsUsageCommandPort usageCommandPort;
    private final UserUsageLimitQueryPort limitQueryPort;
    private final UserUsageLimitCommandPort limitCommandPort;
    private final UserSubscriptionPlanQueryPort planQueryPort;

    /**
     * Records one analytics query against the user's month: an audit row in
     * {@code user_analytics_usage} (which is also the only history the admin dealer drill-down
     * reads) plus the running counters in {@code user_usage_limits}.
     *
     * <p>Called after the query succeeds. Whether those counters actually block anything is the
     * caller's decision — see {@code analytics.usage.enforce-quota}.
     */
    @Transactional
    public void trackQuery(String userId, ModelAnalyticsQuery query) {
        log.debug("Tracking analytics query for user: {}", userId);

        YearMonth currentMonth = YearMonth.now();

        boolean isNewModel = !usageQueryPort.hasUserQueriedModelInMonth(userId, query.getKey(), currentMonth);

        UserAnalyticsUsage usage = UserAnalyticsUsage.create(
                userId,
                query.make(),
                query.model(),
                query.generation(),
                query.generateQueryFingerprint()
        );
        usageCommandPort.save(usage);

        UserUsageLimit limit = limitQueryPort.findByUserIdAndMonth(userId, currentMonth)
                .orElse(UserUsageLimit.create(userId, currentMonth));

        UserUsageLimit updatedLimit = limit.incrementUsage(isNewModel);
        limitCommandPort.save(updatedLimit);

        log.info("User {} has now queried {} unique models and run {} queries in {}",
                userId, updatedLimit.getUniqueModelsQueried(), updatedLimit.getTotalQueries(), currentMonth);
    }

    @Transactional(readOnly = true)
    public UsageStatus checkUsageStatus(String userId, UserSubscriptionPlan plan) {
        YearMonth currentMonth = YearMonth.now();

        UserUsageLimit currentUsage = limitQueryPort.findByUserIdAndMonth(userId, currentMonth)
                .orElse(UserUsageLimit.create(userId, currentMonth));

        boolean modelLimitReached = plan.hasModelLimitReached(currentUsage.getUniqueModelsQueried());
        boolean queryLimitReached = plan.hasQueryLimitReached(currentUsage.getTotalQueries());

        return UsageStatus.builder()
                .userId(userId)
                .planType(plan.getPlanType())
                .uniqueModelsQueried(currentUsage.getUniqueModelsQueried())
                .totalQueries(currentUsage.getTotalQueries())
                .modelLimit(plan.getModelLimitPerMonth())
                .queryLimit(plan.getQueryLimitPerMonth())
                .remainingModels(plan.getRemainingModels(currentUsage.getUniqueModelsQueried()))
                .canQuery(!modelLimitReached && !queryLimitReached)
                .modelLimitReached(modelLimitReached)
                .queryLimitReached(queryLimitReached)
                .build();
    }

    @Transactional(readOnly = true)
    public boolean canUserQuery(String userId, ModelAnalyticsQuery query, UserSubscriptionPlan plan) {
        YearMonth currentMonth = YearMonth.now();
        UserUsageLimit currentUsage = limitQueryPort.findByUserIdAndMonth(userId, currentMonth)
                .orElse(UserUsageLimit.create(userId, currentMonth));

        // Check query limit
        if (plan.hasQueryLimitReached(currentUsage.getTotalQueries())) {
            log.warn("User {} has reached query limit", userId);
            return false;
        }

        // Check if this is a new model and if model limit would be exceeded
        String modelKey = query.getKey();
        boolean isNewModel = !usageQueryPort.hasUserQueriedModelInMonth(userId, modelKey, currentMonth);

        if (isNewModel && plan.hasModelLimitReached(currentUsage.getUniqueModelsQueried())) {
            log.warn("User {} would exceed model limit with new model: {}", userId, modelKey);
            return false;
        }

        return true;
    }

    @Transactional(readOnly = true)
    public Set<String> getQueriedModelsThisMonth(String userId) {
        return usageQueryPort.findUniqueModelsQueriedByUserInMonth(userId, YearMonth.now());
    }

    private UserSubscriptionPlan getUserPlan(String userId) {
        return planQueryPort.findByUserId(userId)
                .orElseGet(() -> UserSubscriptionPlan.builder()
                        .userId(userId)
                        .planType(UserSubscriptionPlan.PlanType.FREE)
                        .modelLimitPerMonth(UserSubscriptionPlan.PlanType.FREE.getModelLimit())
                        .queryLimitPerMonth(UserSubscriptionPlan.PlanType.FREE.getQueryLimit())
                        .build());
    }
}