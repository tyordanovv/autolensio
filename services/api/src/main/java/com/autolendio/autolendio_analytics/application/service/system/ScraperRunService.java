package com.autolendio.autolendio_analytics.application.service.system;

import com.autolendio.autolendio_analytics.application.dto.scraper.ScrapeRunStarted;
import com.autolendio.autolendio_analytics.application.dto.scraper.ScraperRunAccepted;
import com.autolendio.autolendio_analytics.application.dto.scraper.StartScrapeRunCommand;
import com.autolendio.autolendio_analytics.application.dto.system.ScraperRunState;
import com.autolendio.autolendio_analytics.domain.port.out.system.ScraperMetricsPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.ScraperRunPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;

/**
 * Starts manual scrape runs and reports on them.
 *
 * <p>Beyond proxying the scraper, this works out one thing the scraper does not tell us: whether the
 * run being started will still be holding the lock when the nightly run is due — because if it is,
 * the nightly is skipped for that night. A full run is ~2 hours, so kicking one off in the evening
 * quietly costs you the nightly. We warn rather than block; the admin may have meant it.
 */
@Service
public class ScraperRunService {

    private static final Logger log = LoggerFactory.getLogger(ScraperRunService.class);

    private final ScraperRunPort scraperRunPort;
    private final ScraperMetricsPort scraperMetricsPort;
    private final Duration perEndpointEstimate;
    private final Clock clock;

    // Explicit: the second constructor is a test seam (fixed Clock), so Spring must be told which one
    // to inject through.
    @Autowired
    public ScraperRunService(
            ScraperRunPort scraperRunPort,
            ScraperMetricsPort scraperMetricsPort,
            @Value("${app.scraper.minutes-per-endpoint}") double minutesPerEndpoint
    ) {
        this(scraperRunPort, scraperMetricsPort, minutesPerEndpoint, Clock.systemUTC());
    }

    ScraperRunService(
            ScraperRunPort scraperRunPort,
            ScraperMetricsPort scraperMetricsPort,
            double minutesPerEndpoint,
            Clock clock
    ) {
        this.scraperRunPort = scraperRunPort;
        this.scraperMetricsPort = scraperMetricsPort;
        this.perEndpointEstimate = Duration.ofSeconds(Math.round(minutesPerEndpoint * 60));
        this.clock = clock;
    }

    public ScrapeRunStarted start(StartScrapeRunCommand command) {
        ScraperRunAccepted accepted = scraperRunPort.startRun(command);

        Instant estimatedFinish = clock.instant().plus(perEndpointEstimate.multipliedBy(accepted.endpoints()));
        ScrapeRunStarted.NightlyWarning warning = nightlyWarning(estimatedFinish);

        log.info("Manual scrape run {} started: {} endpoint(s), estimated finish {}{}",
                accepted.runId(), accepted.endpoints(), estimatedFinish,
                warning != null ? " — WARNING: likely to skip tonight's scheduled run" : "");

        return new ScrapeRunStarted(
                accepted.runId(),
                accepted.endpoints(),
                accepted.targets(),
                estimatedFinish,
                warning
        );
    }

    public ScraperRunState currentRun() {
        return scraperRunPort.fetchRunState();
    }

    /**
     * Non-null when the run we just started is projected to overrun the nightly's start time. The
     * due time comes from the scraper's own {@code next_run_scheduled} rather than a hardcoded
     * 21:25, so changing the schedule on that side does not silently make this wrong.
     */
    private ScrapeRunStarted.NightlyWarning nightlyWarning(Instant estimatedFinish) {
        Instant nightlyDueAt = parseTimestamp(scraperMetricsPort.fetchState().nextRunScheduled());

        if (nightlyDueAt == null || !estimatedFinish.isAfter(nightlyDueAt)) {
            return null;
        }

        return new ScrapeRunStarted.NightlyWarning(
                ScrapeRunStarted.NightlyWarning.MAY_SKIP_NIGHTLY,
                "This run is likely to still be going at %s, when the scheduled run is due. "
                        .formatted(nightlyDueAt)
                        + "Runs are exclusive, so the scheduled run would be skipped for that night.",
                nightlyDueAt
        );
    }

    /**
     * The scraper is loose about timestamps — {@code next_run_scheduled} has come back both with an
     * offset ("...+03:00") and naive. Naive is read in the server's zone, which is where the scraper
     * runs. Anything we cannot read yields null, which just means "no warning" — an unparseable
     * timestamp must not fail an otherwise-accepted run.
     */
    private Instant parseTimestamp(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }

        try {
            return OffsetDateTime.parse(raw).toInstant();
        } catch (DateTimeParseException ignored) {
            // fall through to the naive form
        }

        try {
            return LocalDateTime.parse(raw).atZone(ZoneId.systemDefault()).toInstant();
        } catch (DateTimeParseException e) {
            log.warn("Could not parse scraper next_run_scheduled '{}' — skipping the nightly-collision check", raw);
            return null;
        }
    }
}
