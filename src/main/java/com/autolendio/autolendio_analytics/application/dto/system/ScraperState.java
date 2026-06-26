package com.autolendio.autolendio_analytics.application.dto.system;

import java.util.List;

public record ScraperState(
        boolean healthy,
        boolean lastRunSuccess,
        String lastRunEnd,
        String nextRunScheduled,
        long totalRuns,
        long failedRuns,
        List<EndpointState> endpoints
) {}