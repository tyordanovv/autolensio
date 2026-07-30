package com.autolendio.autolendio_analytics.application.service.system;

import com.autolendio.autolendio_analytics.application.dto.system.SystemStateDto;
import com.autolendio.autolendio_analytics.domain.port.out.system.ScraperMetricsPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.ScraperRunPort;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class SystemStateService {

    private final ScraperMetricsPort scraperMetricsPort;
    private final ScraperRunPort scraperRunPort;

    public SystemStateService(ScraperMetricsPort scraperMetricsPort, ScraperRunPort scraperRunPort) {
        this.scraperMetricsPort = scraperMetricsPort;
        this.scraperRunPort = scraperRunPort;
    }

    public SystemStateDto getCurrentState() {
        return new SystemStateDto(
                scraperMetricsPort.fetchState(),
                scraperRunPort.fetchRunState(),
                Instant.now()
        );
    }
}
