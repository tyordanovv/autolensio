package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.analytics;

import com.autolendio.autolendio_analytics.domain.model.analytics.AnalyticsConfiguration;
import lombok.Builder;

import java.time.Instant;

@Builder
public record ConfigurationResponse(
        Long id,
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
        String fuel,
        Instant createdAt,
        Instant updatedAt
) {
    public static ConfigurationResponse from(AnalyticsConfiguration config) {
        return ConfigurationResponse.builder()
                .id(config.getId())
                .configurationName(config.getConfigurationName())
                .make(config.getMake())
                .model(config.getModel())
                .generation(config.getGeneration())
                .minPs(config.getMinPs())
                .maxPs(config.getMaxPs())
                .minYear(config.getMinYear())
                .maxYear(config.getMaxYear())
                .minKm(config.getMinKm())
                .maxKm(config.getMaxKm())
                .fuel(config.getFuel())
                .createdAt(config.getCreatedAt())
                .updatedAt(config.getUpdatedAt())
                .build();
    }
}