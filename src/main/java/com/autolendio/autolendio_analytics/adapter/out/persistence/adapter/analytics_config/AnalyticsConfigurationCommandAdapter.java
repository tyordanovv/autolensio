package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.analytics_config;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.AnalyticsConfigurationEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.AnalyticsConfigurationRepository;
import com.autolendio.autolendio_analytics.domain.model.analytics.AnalyticsConfiguration;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.AnalyticsConfigurationCommandPort;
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
        return AnalyticsConfigurationEntityMapper.toDomain(saved);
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
}
