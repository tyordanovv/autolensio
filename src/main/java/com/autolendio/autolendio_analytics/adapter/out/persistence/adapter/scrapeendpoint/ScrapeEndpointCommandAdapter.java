package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.scrapeendpoint;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.ScrapeEndpointEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.ScrapeEndpointRepository;
import com.autolendio.autolendio_analytics.domain.model.admin.ScrapeEndpoint;
import com.autolendio.autolendio_analytics.domain.port.out.admin.ScrapeEndpointCommandPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class ScrapeEndpointCommandAdapter implements ScrapeEndpointCommandPort {

    private final ScrapeEndpointRepository repository;

    @Override
    public ScrapeEndpoint save(ScrapeEndpoint endpoint) {
        log.debug("Saving scrape endpoint: {}/{}", endpoint.getMake(), endpoint.getModel());
        ScrapeEndpointEntity entity = toEntity(endpoint);
        ScrapeEndpointEntity saved = repository.save(entity);
        return ScrapeEndpointEntityMapper.toDomain(saved);
    }

    @Override
    public void deleteById(Long id) {
        log.debug("Deleting scrape endpoint with id: {}", id);
        repository.deleteById(id);
    }

    private ScrapeEndpointEntity toEntity(ScrapeEndpoint domain) {
        return ScrapeEndpointEntity.builder()
                .id(domain.getId())
                .url(domain.getUrl())
                .make(domain.getMake())
                .model(domain.getModel())
                .active(domain.isActive())
                .createdAt(domain.getCreatedAt())
                .build();
    }
}
