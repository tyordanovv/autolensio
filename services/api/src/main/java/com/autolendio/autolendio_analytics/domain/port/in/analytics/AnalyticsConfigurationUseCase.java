package com.autolendio.autolendio_analytics.domain.port.in.analytics;

import com.autolendio.autolendio_analytics.application.dto.model.configuration.SaveConfigurationCommand;
import com.autolendio.autolendio_analytics.domain.model.analytics.AnalyticsConfiguration;

import java.util.List;
import java.util.Optional;

public interface AnalyticsConfigurationUseCase {
    AnalyticsConfiguration save(SaveConfigurationCommand command);
    List<AnalyticsConfiguration> getUserConfigurations(String userId);
    Optional<AnalyticsConfiguration> getById(Long id);
    void delete(Long id, String userId);
}
