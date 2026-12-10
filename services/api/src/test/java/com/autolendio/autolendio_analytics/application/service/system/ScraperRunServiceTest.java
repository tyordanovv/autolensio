package com.autolendio.autolendio_analytics.application.service.system;

import com.autolendio.autolendio_analytics.application.dto.scraper.ScrapeRunStarted;
import com.autolendio.autolendio_analytics.application.dto.scraper.ScraperRunAccepted;
import com.autolendio.autolendio_analytics.application.dto.scraper.StartScrapeRunCommand;
import com.autolendio.autolendio_analytics.application.dto.system.ScraperState;
import com.autolendio.autolendio_analytics.domain.port.out.system.ScraperMetricsPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.ScraperRunPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ScraperRunServiceTest {

    private static final double MINUTES_PER_ENDPOINT = 0.9;

    private final ScraperRunPort runPort = mock(ScraperRunPort.class);
    private final ScraperMetricsPort metricsPort = mock(ScraperMetricsPort.class);

    private ScraperRunService serviceAt(Instant now) {
        return new ScraperRunService(
                runPort, metricsPort, MINUTES_PER_ENDPOINT, Clock.fixed(now, ZoneOffset.UTC));
    }

    private void scraperReportsNightlyDueAt(String nextRunScheduled) {
        when(metricsPort.fetchState()).thenReturn(new ScraperState(
                true,
                new ScraperState.LastRun(null, null, null, null, true),
                new ScraperState.LifetimeStats(0, 1.0, 10, 10),
                nextRunScheduled,
                List.of(),
                Map.of()
        ));
    }

    private void scraperAccepts(int endpoints) {
        when(runPort.startRun(any())).thenReturn(
                new ScraperRunAccepted("20260714T193000", endpoints, List.of("BMW X3")));
    }

    @Test
    void shouldEstimateFinishFromEndpointCount() {
        scraperAccepts(10);
        scraperReportsNightlyDueAt("2026-07-15T21:25:00Z");

        ScrapeRunStarted started = serviceAt(Instant.parse("2026-07-14T12:00:00Z"))
                .start(new StartScrapeRunCommand(List.of("BMW"), null));

        // 10 endpoints * 0.9 min = 9 min
        assertEquals(Instant.parse("2026-07-14T12:09:00Z"), started.estimatedFinish());
        assertEquals("20260714T193000", started.runId());
        assertEquals(10, started.endpoints());
    }

    // The case that costs you a nightly: a full run kicked off in the evening still holds the shared
    // lock at 21:25, so the scheduled run is skipped for that night.
    @Test
    void shouldWarnWhenFullRunWouldOverrunTheNightly() {
        scraperAccepts(139);
        scraperReportsNightlyDueAt("2026-07-14T21:25:00Z");

        ScrapeRunStarted started = serviceAt(Instant.parse("2026-07-14T19:30:00Z"))
                .start(new StartScrapeRunCommand(List.of(), null));

        assertNotNull(started.warning());
        assertEquals(ScrapeRunStarted.NightlyWarning.MAY_SKIP_NIGHTLY, started.warning().code());
        assertEquals(Instant.parse("2026-07-14T21:25:00Z"), started.warning().nightlyDueAt());
        assertTrue(started.warning().message().contains("skipped"));
        // 139 * 0.9 = 125.1 min -> 21:35, past the 21:25 nightly
        assertTrue(started.estimatedFinish().isAfter(Instant.parse("2026-07-14T21:25:00Z")));
    }

    @Test
    void shouldNotWarnWhenRunFinishesBeforeTheNightly() {
        scraperAccepts(1);
        scraperReportsNightlyDueAt("2026-07-14T21:25:00Z");

        ScrapeRunStarted started = serviceAt(Instant.parse("2026-07-14T19:30:00Z"))
                .start(new StartScrapeRunCommand(List.of("BMW"), "X3"));

        assertNull(started.warning());
    }

    @Test
    void shouldNotWarnWhenSameFullRunStartsInTheMorning() {
        scraperAccepts(139);
        scraperReportsNightlyDueAt("2026-07-14T21:25:00Z");

        ScrapeRunStarted started = serviceAt(Instant.parse("2026-07-14T08:00:00Z"))
                .start(new StartScrapeRunCommand(List.of(), null));

        assertNull(started.warning());
    }

    @Test
    void shouldReadNightlyDueAtWithAnOffset() {
        scraperAccepts(139);
        scraperReportsNightlyDueAt("2026-07-14T21:25:00+03:00");

        ScrapeRunStarted started = serviceAt(Instant.parse("2026-07-14T16:30:00Z"))
                .start(new StartScrapeRunCommand(List.of(), null));

        // 21:25+03:00 is 18:25Z; a run finishing 18:35Z overruns it
        assertNotNull(started.warning());
        assertEquals(Instant.parse("2026-07-14T18:25:00Z"), started.warning().nightlyDueAt());
    }

    // A timestamp we cannot read must not fail a run the scraper already accepted — we just lose the
    // warning.
    @Test
    void shouldStillStartRunWhenNightlyScheduleIsUnreadable() {
        scraperAccepts(139);
        scraperReportsNightlyDueAt("not-a-timestamp");

        ScrapeRunStarted started = serviceAt(Instant.parse("2026-07-14T19:30:00Z"))
                .start(new StartScrapeRunCommand(List.of(), null));

        assertNull(started.warning());
        assertEquals("20260714T193000", started.runId());
    }

    @Test
    void shouldStillStartRunWhenScraperReportsNoNextRun() {
        scraperAccepts(139);
        scraperReportsNightlyDueAt(null);

        ScrapeRunStarted started = serviceAt(Instant.parse("2026-07-14T19:30:00Z"))
                .start(new StartScrapeRunCommand(List.of(), null));

        assertNull(started.warning());
        assertEquals(139, started.endpoints());
    }
}
