package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.analytics_config;

import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.AnalyticsConfigurationRepository;
import com.autolendio.autolendio_analytics.domain.model.AnalyticsConfiguration;
import com.autolendio.autolendio_analytics.domain.port.out.AnalyticsConfigurationQueryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
@Slf4j
public class AnalyticsConfigurationQueryAdapter implements AnalyticsConfigurationQueryPort {

    private final AnalyticsConfigurationRepository repository;

    @Override
    public Optional<AnalyticsConfiguration> findById(Long id) {
        log.debug("Finding analytics configuration by id: {}", id);
        return repository.findById(id).map(AnalyticsConfigurationEntityMapper::toDomain);
    }

    @Override
    public List<AnalyticsConfiguration> findByUserId(String userId) {
        log.debug("Finding analytics configurations for user: {}", userId);
        return repository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(AnalyticsConfigurationEntityMapper::toDomain)
                .toList();
    }
}
