package com.autolendio.autolendio_analytics.application.dto.system;

import java.util.List;
import java.util.Map;

public record ScraperState(
        boolean healthy,
        LastRun lastRun,
        LifetimeStats lifetimeStats,
        String nextRunScheduled,
        List<Object> latestResults,
        Map<String, Object> endpoints
) {
    public record LastRun(
            Double durationSeconds,
            String end,
            String error,
            String start,
            boolean success
    ) {}

    public record LifetimeStats(
            long failedRuns,
            double successRate,
            long successfulRuns,
            long totalRuns
    ) {}
}
