package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.controller.system.SystemStateController;
import com.autolendio.autolendio_analytics.application.dto.system.ScraperRunState;
import com.autolendio.autolendio_analytics.application.dto.system.ScraperRunStatus;
import com.autolendio.autolendio_analytics.application.dto.system.ScraperState;
import com.autolendio.autolendio_analytics.application.dto.system.SystemStateDto;
import com.autolendio.autolendio_analytics.application.service.system.SystemStateService;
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
import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class SystemStateControllerTest {

    @Mock
    private SystemStateService systemStateService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new SystemStateController(systemStateService)).build();
    }

    @Test
    void shouldReturnSystemStateWithHealthyScraper() throws Exception {
        ScraperState scraper = new ScraperState(
                true,
                new ScraperState.LastRun(3.5, "2024-01-01T10:00:00Z", null, "2024-01-01T09:59:56Z", true),
                new ScraperState.LifetimeStats(1, 0.97, 41, 42),
                "2024-01-01T11:00:00Z",
                List.of(),
                Map.of()
        );
        ScraperRunState manualRun = new ScraperRunState(
                ScraperRunStatus.RUNNING, "20260714T120000", List.of("BMW X3"),
                "2026-07-14T12:00:00", null, 41.2, null,
                new ScraperRunState.Totals(1, 0, 26, 0, 1), List.of());
        when(systemStateService.getCurrentState())
                .thenReturn(new SystemStateDto(scraper, manualRun, Instant.parse("2024-01-01T12:00:00Z")));

        mockMvc.perform(get("/api/system/state").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scraper.healthy").value(true))
                .andExpect(jsonPath("$.scraper.lastRun.success").value(true))
                .andExpect(jsonPath("$.scraper.lastRun.end").value("2024-01-01T10:00:00Z"))
                .andExpect(jsonPath("$.scraper.lifetimeStats.totalRuns").value(42))
                .andExpect(jsonPath("$.scraper.lifetimeStats.failedRuns").value(1))
                .andExpect(jsonPath("$.manualRun.status").value("running"))
                .andExpect(jsonPath("$.manualRun.runId").value("20260714T120000"))
                .andExpect(jsonPath("$.manualRun.totals.listings").value(26))
                .andExpect(jsonPath("$.serverTime").value("2024-01-01T12:00:00Z"));
    }

    @Test
    void shouldReturnSystemStateWithUnhealthyScraper() throws Exception {
        ScraperState scraper = new ScraperState(
                false,
                new ScraperState.LastRun(null, null, null, null, false),
                new ScraperState.LifetimeStats(0, 0.0, 0, 0),
                null,
                List.of(),
                Map.of()
        );
        when(systemStateService.getCurrentState()).thenReturn(
                new SystemStateDto(scraper, ScraperRunState.unavailable(), Instant.parse("2024-01-01T12:00:00Z")));

        mockMvc.perform(get("/api/system/state").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scraper.healthy").value(false))
                .andExpect(jsonPath("$.scraper.lastRun.success").value(false))
                .andExpect(jsonPath("$.scraper.lifetimeStats.totalRuns").value(0))
                .andExpect(jsonPath("$.scraper.endpoints").isEmpty())
                .andExpect(jsonPath("$.manualRun.status").value("unavailable"));
    }
}
