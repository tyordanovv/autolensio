package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.analytics_config;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.AnalyticsConfigurationEntity;
import com.autolendio.autolendio_analytics.domain.model.analytics.AnalyticsConfiguration;

final class AnalyticsConfigurationEntityMapper {

    private AnalyticsConfigurationEntityMapper() {}

    static AnalyticsConfiguration toDomain(AnalyticsConfigurationEntity entity) {
        return AnalyticsConfiguration.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .configurationName(entity.getConfigurationName())
                .make(entity.getMake())
                .model(entity.getModel())
                .generation(entity.getGeneration())
                .minPs(entity.getMinPs())
                .maxPs(entity.getMaxPs())
                .minYear(entity.getMinYear())
                .maxYear(entity.getMaxYear())
                .minKm(entity.getMinKm())
                .maxKm(entity.getMaxKm())
                .fuel(entity.getFuel())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
