package com.autolendio.autolendio_analytics.domain.model.analytics;

import lombok.Builder;
import lombok.Value;
import lombok.With;

import java.time.Instant;
import java.time.YearMonth;

@Value
@Builder
@With
public class UserAnalyticsUsage {
    Long id;
    String userId;
    String make;
    String model;
    String generation;
    YearMonth usageMonth;
    Instant queriedAt;
    String queryFingerprint;

    public static UserAnalyticsUsage create(
            String userId,
            String make,
            String model,
            String generation,
            String queryFingerprint
    ) {
        return UserAnalyticsUsage.builder()
                .userId(userId)
                .make(make)
                .model(model)
                .generation(generation)
                .usageMonth(YearMonth.now())
                .queriedAt(Instant.now())
                .queryFingerprint(queryFingerprint)
                .build();
    }

    public String getModelKey() {
        return String.format("%s:%s:%s", make, model, generation);
    }
}