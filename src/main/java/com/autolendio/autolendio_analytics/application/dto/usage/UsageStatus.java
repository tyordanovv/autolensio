package com.autolendio.autolendio_analytics.application.dto.usage;

import com.autolendio.autolendio_analytics.domain.model.auth.UserSubscriptionPlan;
import lombok.Builder;

@Builder
public record UsageStatus(
        String userId,
        UserSubscriptionPlan.PlanType planType,
        int uniqueModelsQueried,
        int totalQueries,
        int modelLimit,
        int queryLimit,
        int remainingModels,
        boolean canQuery,
        boolean modelLimitReached,
        boolean queryLimitReached
) {}