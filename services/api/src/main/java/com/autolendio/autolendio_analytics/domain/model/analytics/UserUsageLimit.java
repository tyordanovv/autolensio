package com.autolendio.autolendio_analytics.domain.model.analytics;

import lombok.Builder;
import lombok.Value;
import lombok.With;

import java.time.Instant;
import java.time.YearMonth;

@Value
@Builder
@With
public class UserUsageLimit {
    Long id;
    String userId;
    YearMonth usageMonth;
    int uniqueModelsQueried;
    int totalQueries;
    Instant lastUpdated;

    public static UserUsageLimit create(String userId, YearMonth month) {
        return UserUsageLimit.builder()
                .userId(userId)
                .usageMonth(month)
                .uniqueModelsQueried(0)
                .totalQueries(0)
                .lastUpdated(Instant.now())
                .build();
    }

    public UserUsageLimit incrementUsage(boolean isNewModel) {
        return this
                .withTotalQueries(totalQueries + 1)
                .withUniqueModelsQueried(uniqueModelsQueried + (isNewModel ? 1 : 0))
                .withLastUpdated(Instant.now());
    }
}