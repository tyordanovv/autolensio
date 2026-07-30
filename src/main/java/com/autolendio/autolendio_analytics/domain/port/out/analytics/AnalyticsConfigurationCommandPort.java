package com.autolendio.autolendio_analytics.domain.port.out.analytics;

import com.autolendio.autolendio_analytics.domain.model.analytics.AnalyticsConfiguration;

public interface AnalyticsConfigurationCommandPort {
    AnalyticsConfiguration save(AnalyticsConfiguration configuration);
    void deleteById(Long id);
}