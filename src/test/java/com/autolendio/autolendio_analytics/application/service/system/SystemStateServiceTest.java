package com.autolendio.autolendio_analytics.application.service.system;

import com.autolendio.autolendio_analytics.application.dto.system.ScraperRunState;
import com.autolendio.autolendio_analytics.application.dto.system.ScraperRunStatus;
import com.autolendio.autolendio_analytics.application.dto.system.ScraperState;
import com.autolendio.autolendio_analytics.application.dto.system.SystemStateDto;
import com.autolendio.autolendio_analytics.domain.port.out.system.ScraperMetricsPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.ScraperRunPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SystemStateServiceTest {

    @Mock
    private ScraperMetricsPort scraperMetricsPort;

    @Mock
    private ScraperRunPort scraperRunPort;

    @InjectMocks
    private SystemStateService service;

    @Test
    void shouldReturnScraperStateAndServerTime() {
        ScraperState scraperState = new ScraperState(
                true,
                new ScraperState.LastRun(null, "2024-01-01T10:00:00Z", null, null, true),
                new ScraperState.LifetimeStats(0, 1.0, 10, 10),
                "2024-01-01T11:00:00Z",
                List.of(),
                Map.of()
        );
        when(scraperMetricsPort.fetchState()).thenReturn(scraperState);
        when(scraperRunPort.fetchRunState()).thenReturn(ScraperRunState.idle());

        SystemStateDto result = service.getCurrentState();

        assertEquals(scraperState, result.scraper());
        assertEquals(ScraperRunStatus.IDLE, result.manualRun().status());
        assertNotNull(result.serverTime());
    }

    @Test
    void shouldReturnUnhealthyScraperStateWhenPortReturnsUnhealthy() {
        ScraperState unhealthy = new ScraperState(
                false,
                new ScraperState.LastRun(null, null, null, null, false),
                new ScraperState.LifetimeStats(0, 0.0, 0, 0),
                null,
                List.of(),
                Map.of()
        );
        when(scraperMetricsPort.fetchState()).thenReturn(unhealthy);
        when(scraperRunPort.fetchRunState()).thenReturn(ScraperRunState.unavailable());

        SystemStateDto result = service.getCurrentState();

        assertFalse(result.scraper().healthy());
        assertTrue(result.scraper().endpoints().isEmpty());
        assertEquals(ScraperRunStatus.UNAVAILABLE, result.manualRun().status());
        assertNotNull(result.serverTime());
    }

    // A manual run in flight is the reason the nightly would be skipped, so it has to reach the
    // dashboard — this is the field the websocket push carries every 5s.
    @Test
    void shouldCarryAnInFlightManualRun() {
        when(scraperMetricsPort.fetchState()).thenReturn(new ScraperState(
                true,
                new ScraperState.LastRun(null, null, null, null, true),
                new ScraperState.LifetimeStats(0, 1.0, 10, 10),
                "2026-07-14T21:25:00Z",
                List.of(),
                Map.of()
        ));
        when(scraperRunPort.fetchRunState()).thenReturn(new ScraperRunState(
                ScraperRunStatus.RUNNING, "20260714T120000", List.of("BMW X3"),
                "2026-07-14T12:00:00", null, 41.2, null,
                ScraperRunState.Totals.empty(), List.of()));

        SystemStateDto result = service.getCurrentState();

        assertTrue(result.manualRun().isRunning());
        assertEquals("20260714T120000", result.manualRun().runId());
        assertEquals(List.of("BMW X3"), result.manualRun().targets());
    }
}
