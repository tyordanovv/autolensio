package com.autolendio.autolendio_analytics.application.service.system;

import com.autolendio.autolendio_analytics.application.dto.system.SystemStateDto;
import com.autolendio.autolendio_analytics.domain.port.out.ScraperMetricsPort;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class SystemStateService {

    private final ScraperMetricsPort scraperMetricsPort;

    public SystemStateService(ScraperMetricsPort scraperMetricsPort) {
        this.scraperMetricsPort = scraperMetricsPort;
    }

    public SystemStateDto getCurrentState() {
        return new SystemStateDto(
                scraperMetricsPort.fetchState(),
                Instant.now()
        );
    }
}