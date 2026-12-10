package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.controller.system.ScraperRunController;
import com.autolendio.autolendio_analytics.application.dto.scraper.ScrapeRunStarted;
import com.autolendio.autolendio_analytics.application.dto.system.ScraperRunState;
import com.autolendio.autolendio_analytics.application.dto.system.ScraperRunStatus;
import com.autolendio.autolendio_analytics.application.service.system.ScraperRunService;
import com.autolendio.autolendio_analytics.domain.exception.system.ScraperBusyException;
import com.autolendio.autolendio_analytics.domain.exception.system.ScraperSelectionNotFoundException;
import com.autolendio.autolendio_analytics.domain.exception.system.ScraperUnavailableException;
import com.autolendio.autolendio_analytics.infrastructure.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ScraperRunControllerTest {

    @Mock
    private ScraperRunService scraperRunService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ScraperRunController(scraperRunService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void shouldAcceptRunAndReturn202() throws Exception {
        when(scraperRunService.start(any())).thenReturn(new ScrapeRunStarted(
                "20260714T120000", 2, List.of("BMW X3", "BMW X5"),
                Instant.parse("2026-07-14T12:02:00Z"), null));

        mockMvc.perform(post("/api/admin/scraper/run")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"make": "BMW"}
                                """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.runId").value("20260714T120000"))
                .andExpect(jsonPath("$.endpoints").value(2))
                .andExpect(jsonPath("$.targets[0]").value("BMW X3"))
                .andExpect(jsonPath("$.warning").doesNotExist());
    }

    // An absent body is a full run, not a bad request.
    @Test
    void shouldAcceptRunWithNoBodyAtAll() throws Exception {
        when(scraperRunService.start(any())).thenReturn(new ScrapeRunStarted(
                "20260714T120000", 139, List.of(),
                Instant.parse("2026-07-14T14:05:00Z"), null));

        mockMvc.perform(post("/api/admin/scraper/run"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.endpoints").value(139));
    }

    @Test
    void shouldSurfaceTheNightlySkipWarning() throws Exception {
        when(scraperRunService.start(any())).thenReturn(new ScrapeRunStarted(
                "20260714T193000", 139, List.of(),
                Instant.parse("2026-07-14T21:35:00Z"),
                new ScrapeRunStarted.NightlyWarning(
                        ScrapeRunStarted.NightlyWarning.MAY_SKIP_NIGHTLY,
                        "This run is likely to still be going at 2026-07-14T21:25:00Z, when the scheduled run is due.",
                        Instant.parse("2026-07-14T21:25:00Z"))));

        mockMvc.perform(post("/api/admin/scraper/run"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.warning.code").value("MAY_SKIP_NIGHTLY"))
                .andExpect(jsonPath("$.warning.nightlyDueAt").value("2026-07-14T21:25:00Z"));
    }

    // 409 is the shared lock — another manual run, or the nightly. The admin should see what they hit.
    @Test
    void shouldReturn409WithTheRunThatHoldsTheLock() throws Exception {
        ScraperRunState current = new ScraperRunState(
                ScraperRunStatus.RUNNING, "20260714T212500", List.of("BMW X3"),
                "2026-07-14T21:25:00", null, 41.2, null,
                ScraperRunState.Totals.empty(), List.of());
        when(scraperRunService.start(any())).thenThrow(new ScraperBusyException(current));

        mockMvc.perform(post("/api/admin/scraper/run"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("SCRAPER_BUSY"))
                .andExpect(jsonPath("$.details.currentRun.runId").value("20260714T212500"))
                .andExpect(jsonPath("$.details.currentRun.status").value("running"));
    }

    @Test
    void shouldReturn404WhenNoEndpointMatches() throws Exception {
        when(scraperRunService.start(any()))
                .thenThrow(new ScraperSelectionNotFoundException("no active endpoint for make 'Lada'"));

        mockMvc.perform(post("/api/admin/scraper/run")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"make": "Lada"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NO_MATCHING_ENDPOINTS"));
    }

    @Test
    void shouldReturn400WhenModelHasNoSingleMake() throws Exception {
        mockMvc.perform(post("/api/admin/scraper/run")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"model": "X3"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("'model' requires exactly one 'make'"));
    }

    // Our misconfiguration, not the caller's fault.
    @Test
    void shouldReturn502WhenScraperIsUnavailable() throws Exception {
        when(scraperRunService.start(any()))
                .thenThrow(new ScraperUnavailableException("Manual runs are not enabled on the scraper"));

        mockMvc.perform(post("/api/admin/scraper/run"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.error").value("SCRAPER_UNAVAILABLE"));
    }

    @Test
    void shouldReturnCurrentRunState() throws Exception {
        when(scraperRunService.currentRun()).thenReturn(new ScraperRunState(
                ScraperRunStatus.COMPLETED, "20260714T120000", List.of("BMW X3"),
                "2026-07-14T12:00:00", "2026-07-14T12:00:41", 41.2, null,
                new ScraperRunState.Totals(1, 0, 26, 0, 1),
                List.of(new ScraperRunState.EndpointResult(
                        "BMW_X3", "BMW", "X3", true, 26, 0, 1, 12.4, null))));

        mockMvc.perform(get("/api/admin/scraper/run"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("completed"))
                .andExpect(jsonPath("$.runId").value("20260714T120000"))
                .andExpect(jsonPath("$.totals.listings").value(26))
                .andExpect(jsonPath("$.results[0].endpointId").value("BMW_X3"))
                .andExpect(jsonPath("$.results[0].listingsCount").value(26));
    }
}
