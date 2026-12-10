package com.autolendio.autolendio_analytics.domain.model.auth;

import lombok.Builder;
import lombok.Getter;
import lombok.Value;

@Value
@Builder
public class UserSubscriptionPlan {
    String userId;
    PlanType planType;
    int modelLimitPerMonth;
    int queryLimitPerMonth;

    @Getter
    public enum PlanType {
        FREE(5, 50),
        BASIC(20, 500),
        PREMIUM(100, -1), // -1 = unlimited
        ENTERPRISE(-1, -1);

        private final int modelLimit;
        private final int queryLimit;

        PlanType(int modelLimit, int queryLimit) {
            this.modelLimit = modelLimit;
            this.queryLimit = queryLimit;
        }

    }

    public boolean hasModelLimitReached(int currentUsage) {
        if (modelLimitPerMonth == -1) return false; // unlimited
        return currentUsage >= modelLimitPerMonth;
    }

    public boolean hasQueryLimitReached(int currentUsage) {
        if (queryLimitPerMonth == -1) return false; // unlimited
        return currentUsage >= queryLimitPerMonth;
    }

    public int getRemainingModels(int currentUsage) {
        if (modelLimitPerMonth == -1) return Integer.MAX_VALUE;
        return Math.max(0, modelLimitPerMonth - currentUsage);
    }
}