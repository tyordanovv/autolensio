package com.autolendio.autolendio_analytics.domain.model.analytics;

import lombok.Builder;
import lombok.Value;
import java.time.Instant;

@Value
@Builder(toBuilder = true)
public class AnalyticsConfiguration {

    Long id;
    String userId;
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
        validateName(configurationName);
        validateRanges(minPs, maxPs, minYear, maxYear, minKm, maxKm);

        Instant now = Instant.now();

        return AnalyticsConfiguration.builder()
                .userId(userId)
                .configurationName(configurationName.trim())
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
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    public AnalyticsConfiguration update(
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
        validateName(configurationName);
        validateRanges(minPs, maxPs, minYear, maxYear, minKm, maxKm);

        return this.toBuilder()
                .configurationName(configurationName.trim())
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
                .updatedAt(Instant.now())
                .build();
    }

    private static void validateName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Configuration name cannot be blank");
        }

        if (name.length() > 100) {
            throw new IllegalArgumentException("Configuration name too long");
        }
    }

    private static void validateRanges(
            Integer minPs, Integer maxPs,
            Integer minYear, Integer maxYear,
            Integer minKm, Integer maxKm
    ) {
        validateRange(minPs, maxPs, "PS");
        validateRange(minYear, maxYear, "Year");
        validateRange(minKm, maxKm, "Km");
    }

    private static void validateRange(Integer min, Integer max, String label) {
        if (min != null && max != null && min > max) {
            throw new IllegalArgumentException(
                    "%s min cannot be greater than max".formatted(label));
        }
    }
}