package com.autolendio.autolendio_analytics.domain.model;

import com.autolendio.autolendio_analytics.application.dto.model.ModelAnalyticsQuery;
import lombok.Builder;
import lombok.Value;
import lombok.With;
import java.time.Instant;

@Value
@Builder
@With
public class AnalyticsConfiguration {
    Long id;
    String userId; // or Long userId, depending on your auth setup
    String configurationName;
    String make;
    String model;
    String generation;
    Integer minPs;
    Integer maxPs;
    Integer minYear;
    Integer maxYear;
    Integer minKm;
    Integer maxKm;
    String fuel;
    Instant createdAt;
    Instant updatedAt;

    public static AnalyticsConfiguration create(
            String userId,
            String configurationName,
            String make,
            String model,
            String generation,
            Integer minPs,
            Integer maxPs,
            Integer minYear,
            Integer maxYear,
            Integer minKm,
            Integer maxKm,
            String fuel
    ) {
        return AnalyticsConfiguration.builder()
                .userId(userId)
                .configurationName(configurationName)
                .make(make)
                .model(model)
                .generation(generation)
                .minPs(minPs)
                .maxPs(maxPs)
                .minYear(minYear)
                .maxYear(maxYear)
                .minKm(minKm)
                .maxKm(maxKm)
                .fuel(fuel)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
    }

    public ModelAnalyticsQuery toAnalyticsQuery() {
        return new ModelAnalyticsQuery(
                make, model, generation,
                minPs, maxPs,
                minYear, maxYear,
                minKm, maxKm,
                fuel
        );
    }
}