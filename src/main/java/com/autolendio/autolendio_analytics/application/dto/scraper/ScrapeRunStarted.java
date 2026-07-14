package com.autolendio.autolendio_analytics.application.dto.scraper;

import java.time.Instant;
import java.util.List;

/**
 * The scraper's acceptance, plus what we worked out about its consequences.
 *
 * <p>{@code warning} is non-null when the run we just started looks likely to still hold the lock
 * when the nightly scheduled run is due — in which case the nightly is skipped for that night. We
 * report it rather than block it: the admin may well have meant to do exactly this.
 */
public record ScrapeRunStarted(
        String runId,
        int endpoints,
        List<String> targets,
        Instant estimatedFinish,
        NightlyWarning warning
) {

    public record NightlyWarning(
            String code,
            String message,
            Instant nightlyDueAt
    ) {
        public static final String MAY_SKIP_NIGHTLY = "MAY_SKIP_NIGHTLY";
    }
}
