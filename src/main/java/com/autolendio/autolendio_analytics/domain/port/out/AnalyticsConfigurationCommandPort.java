package com.autolendio.autolendio_analytics.domain.port.out;

import com.autolendio.autolendio_analytics.domain.model.AnalyticsConfiguration;

public interface AnalyticsConfigurationCommandPort {
    AnalyticsConfiguration save(AnalyticsConfiguration configuration);
    void deleteById(Long id);
}