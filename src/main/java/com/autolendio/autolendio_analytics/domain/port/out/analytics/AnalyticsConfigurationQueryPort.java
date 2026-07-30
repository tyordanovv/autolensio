package com.autolendio.autolendio_analytics.domain.port.out.analytics;

import com.autolendio.autolendio_analytics.domain.model.analytics.AnalyticsConfiguration;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface AnalyticsConfigurationQueryPort {
    Optional<AnalyticsConfiguration> findById(Long id);
    List<AnalyticsConfiguration> findByUserId(String userId);

    /** Saved-configuration count per user id. Users with none are absent. */
    Map<String, Long> countByUser();
}