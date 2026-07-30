package com.autolendio.autolendio_analytics.application.mapper;

import com.autolendio.autolendio_analytics.application.dto.model.ModelAnalyticsQuery;
import com.autolendio.autolendio_analytics.domain.model.analytics.AnalyticsConfiguration;

public class AnalyticsConfigurationMapper {

    private AnalyticsConfigurationMapper() { }

    public static ModelAnalyticsQuery toModelAnalyticsQuery(AnalyticsConfiguration config) {
        return new ModelAnalyticsQuery(
                config.getMake(),
                config.getModel(),
                config.getGeneration(),
                config.getMinPs(),
                config.getMaxPs(),
                config.getMinYear(),
                config.getMaxYear(),
                config.getMinKm(),
                config.getMaxKm(),
                config.getFuel(),
                // saved configurations don't store gearbox / all-wheel-drive filters (yet)
                null,
                null
        );
    }
}