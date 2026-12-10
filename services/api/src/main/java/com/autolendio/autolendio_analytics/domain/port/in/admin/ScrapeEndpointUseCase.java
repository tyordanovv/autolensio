package com.autolendio.autolendio_analytics.domain.port.in.admin;

import com.autolendio.autolendio_analytics.application.dto.scrapeendpoint.SaveScrapeEndpointCommand;
import com.autolendio.autolendio_analytics.application.dto.scrapeendpoint.ScrapeEndpointView;

import java.util.List;

public interface ScrapeEndpointUseCase {
    ScrapeEndpointView create(SaveScrapeEndpointCommand command);
    ScrapeEndpointView update(Long id, SaveScrapeEndpointCommand command);
    void delete(Long id);
    List<ScrapeEndpointView> getAll();
}
