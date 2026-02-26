package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.analytics_config;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.AnalyticsConfigurationEntity;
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
        return repository.findById(id).map(this::toDomain);
    }

    @Override
    public List<AnalyticsConfiguration> findByUserId(String userId) {
        log.debug("Finding analytics configurations for user: {}", userId);
        return repository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public boolean existsByUserIdAndConfigurationName(String userId, String configurationName) {
        return repository.existsByUserIdAndConfigurationName(userId, configurationName);
    }

    private AnalyticsConfiguration toDomain(AnalyticsConfigurationEntity entity) {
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