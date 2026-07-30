package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.scrapeendpoint;

import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.ScrapeEndpointRepository;
import com.autolendio.autolendio_analytics.domain.model.admin.ScrapeEndpoint;
import com.autolendio.autolendio_analytics.domain.port.out.admin.ScrapeEndpointQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class ScrapeEndpointQueryAdapter implements ScrapeEndpointQueryPort {

    private final ScrapeEndpointRepository repository;

    @Override
    public List<ScrapeEndpoint> findAll() {
        return repository.findAll().stream()
                .map(ScrapeEndpointEntityMapper::toDomain)
                .toList();
    }

    @Override
    public Optional<ScrapeEndpoint> findById(Long id) {
        return repository.findById(id).map(ScrapeEndpointEntityMapper::toDomain);
    }
}
