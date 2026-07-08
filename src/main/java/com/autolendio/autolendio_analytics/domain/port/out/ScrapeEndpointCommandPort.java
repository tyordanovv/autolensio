package com.autolendio.autolendio_analytics.domain.port.out;

import com.autolendio.autolendio_analytics.domain.model.ScrapeEndpoint;

public interface ScrapeEndpointCommandPort {
    ScrapeEndpoint save(ScrapeEndpoint endpoint);
    void deleteById(Long id);
}
