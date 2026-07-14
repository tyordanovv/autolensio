package com.autolendio.autolendio_analytics.application.dto.system;

import java.util.List;

/**
 * The scraper's manual-run slot, as reported by its {@code GET /run}.
 *
 * <p>There is only ever one — the scraper keeps a single run's state, and the lock behind it is
 * shared with the nightly scheduled run. So a RUNNING here means <em>nothing else can start</em>,
 * whether it was kicked off by an admin or by the scheduler.
 */
public record ScraperRunState(
        ScraperRunStatus status,
        String runId,
        List<String> targets,
        String startedAt,
        String completedAt,
        Double durationSeconds,
        String error,
        Totals totals,
        List<EndpointResult> results
) {

    public record Totals(
            int endpoints,
            int failedEndpoints,
            int listings,
            int newListings,
            int updatedListings
    ) {
        public static Totals empty() {
            return new Totals(0, 0, 0, 0, 0);
        }
    }

    public record EndpointResult(
            String endpointId,
            String brand,
            String model,
            boolean success,
            int listingsCount,
            int newListings,
            int updatedListings,
            Double durationSeconds,
            String error
    ) {}

    public boolean isRunning() {
        return status == ScraperRunStatus.RUNNING;
    }

    public static ScraperRunState idle() {
        return new ScraperRunState(
                ScraperRunStatus.IDLE, null, List.of(), null, null, null, null,
                Totals.empty(), List.of()
        );
    }

    public static ScraperRunState unavailable() {
        return new ScraperRunState(
                ScraperRunStatus.UNAVAILABLE, null, List.of(), null, null, null, null,
                Totals.empty(), List.of()
        );
    }
}
