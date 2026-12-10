package com.autolendio.autolendio_analytics.domain.port.out.admin;

import com.autolendio.autolendio_analytics.domain.model.admin.ScrapeEndpoint;

public interface ScrapeEndpointCommandPort {
    ScrapeEndpoint save(ScrapeEndpoint endpoint);
    void deleteById(Long id);
}
