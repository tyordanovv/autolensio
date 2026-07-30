package com.autolendio.autolendio_analytics.domain.port.out.admin;

import com.autolendio.autolendio_analytics.domain.model.admin.ScrapeEndpoint;

import java.util.List;
import java.util.Optional;

public interface ScrapeEndpointQueryPort {
    List<ScrapeEndpoint> findAll();
    Optional<ScrapeEndpoint> findById(Long id);
}
