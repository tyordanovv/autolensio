package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.analytics_config;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.AnalyticsConfigurationEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.AnalyticsConfigurationRepository;
import com.autolendio.autolendio_analytics.domain.model.AnalyticsConfiguration;
import com.autolendio.autolendio_analytics.domain.port.out.AnalyticsConfigurationCommandPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class AnalyticsConfigurationCommandAdapter implements AnalyticsConfigurationCommandPort {

    private final AnalyticsConfigurationRepository repository;

    @Override
    public AnalyticsConfiguration save(AnalyticsConfiguration configuration) {
        log.debug("Saving analytics configuration: {}", configuration.getConfigurationName());
        AnalyticsConfigurationEntity entity = toEntity(configuration);
        AnalyticsConfigurationEntity saved = repository.save(entity);
        return toDomain(saved);
    }

    @Override
    public void deleteById(Long id) {
        log.debug("Deleting analytics configuration with id: {}", id);
        repository.deleteById(id);
    }

    private AnalyticsConfigurationEntity toEntity(AnalyticsConfiguration domain) {
        return AnalyticsConfigurationEntity.builder()
                .id(domain.getId())
                .userId(domain.getUserId())
                .configurationName(domain.getConfigurationName())
                .make(domain.getMake())
                .model(domain.getModel())
                .generation(domain.getGeneration())
                .minPs(domain.getMinPs())
                .maxPs(domain.getMaxPs())
                .minYear(domain.getMinYear())
                .maxYear(domain.getMaxYear())
                .minKm(domain.getMinKm())
                .maxKm(domain.getMaxKm())
                .fuel(domain.getFuel())
                .createdAt(domain.getCreatedAt())
                .updatedAt(domain.getUpdatedAt())
                .build();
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