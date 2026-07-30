package com.autolendio.autolendio_analytics.domain.port.out.system;

import com.autolendio.autolendio_analytics.application.dto.system.ScraperState;

public interface ScraperMetricsPort {
    ScraperState fetchState();
}