package com.autolendio.autolendio_analytics.adapter.out.scraper;

import com.autolendio.autolendio_analytics.application.dto.system.ScraperState;
import com.autolendio.autolendio_analytics.domain.port.out.ScraperMetricsPort;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Component
public class ScraperHttpAdapter implements ScraperMetricsPort {

    private static final Logger log = LoggerFactory.getLogger(ScraperHttpAdapter.class);

    private final RestClient restClient;

    public ScraperHttpAdapter() {
        this(RestClient.builder().baseUrl("http://localhost:8080"));
    }

    ScraperHttpAdapter(RestClient.Builder builder) {
        this.restClient = builder.build();
    }

    @Override
    public ScraperState fetchState() {
        try {
            ApiResponse response = restClient.get()
                    .uri("/metrics")
                    .retrieve()
                    .body(ApiResponse.class);

            return response != null ? toState(response) : unreachable();
        } catch (Exception e) {
            log.debug("Scraper unreachable: {}", e.getMessage());
            return unreachable();
        }
    }

    private ScraperState toState(ApiResponse api) {
        ScraperState.LastRun lastRun = api.lastRun() != null
                ? new ScraperState.LastRun(
                        api.lastRun().durationSeconds(),
                        api.lastRun().end(),
                        api.lastRun().error(),
                        api.lastRun().start(),
                        api.lastRun().success())
                : new ScraperState.LastRun(null, null, null, null, false);

        ScraperState.LifetimeStats stats = api.lifetimeStats() != null
                ? new ScraperState.LifetimeStats(
                        api.lifetimeStats().failedRuns(),
                        api.lifetimeStats().successRate(),
                        api.lifetimeStats().successfulRuns(),
                        api.lifetimeStats().totalRuns())
                : new ScraperState.LifetimeStats(0, 0.0, 0, 0);

        boolean healthy = lastRun.success() && api.nextRunScheduled() != null;

        return new ScraperState(
                healthy,
                lastRun,
                stats,
                api.nextRunScheduled(),
                api.latestResults() != null ? api.latestResults() : List.of(),
                api.endpoints() != null ? api.endpoints() : Map.of()
        );
    }

    private static ScraperState unreachable() {
        return new ScraperState(
                false,
                new ScraperState.LastRun(null, null, null, null, false),
                new ScraperState.LifetimeStats(0, 0.0, 0, 0),
                null,
                List.of(),
                Map.of()
        );
    }

    // ── JSON deserialization target — mirrors the scraper API response exactly ──

    private record ApiResponse(
            @JsonProperty("last_run")        LastRunRaw lastRun,
            @JsonProperty("lifetime_stats")  LifetimeStatsRaw lifetimeStats,
            @JsonProperty("next_run_scheduled") String nextRunScheduled,
            @JsonProperty("latest_results")  List<Object> latestResults,
            Map<String, Object> endpoints
    ) {
        private record LastRunRaw(
                @JsonProperty("duration_seconds") Double durationSeconds,
                String end,
                String error,
                String start,
                boolean success
        ) {}

        private record LifetimeStatsRaw(
                @JsonProperty("failed_runs")    long failedRuns,
                @JsonProperty("success_rate")   double successRate,
                @JsonProperty("successful_runs") long successfulRuns,
                @JsonProperty("total_runs")     long totalRuns
        ) {}
    }
}
