package com.autolendio.autolendio_analytics.adapter.in.web.controller;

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
        ScraperState scraper = new ScraperState(true, true, "2024-01-01T10:00:00Z", "2024-01-01T11:00:00Z", 42, 1, List.of());
        when(systemStateService.getCurrentState()).thenReturn(new SystemStateDto(scraper, Instant.parse("2024-01-01T12:00:00Z")));

        mockMvc.perform(get("/api/system/state").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scraper.healthy").value(true))
                .andExpect(jsonPath("$.scraper.lastRunSuccess").value(true))
                .andExpect(jsonPath("$.scraper.totalRuns").value(42))
                .andExpect(jsonPath("$.scraper.failedRuns").value(1))
                .andExpect(jsonPath("$.serverTime").value("2024-01-01T12:00:00Z"));
    }

    @Test
    void shouldReturnSystemStateWithUnhealthyScraper() throws Exception {
        ScraperState scraper = new ScraperState(false, false, null, null, 0, 0, List.of());
        when(systemStateService.getCurrentState()).thenReturn(new SystemStateDto(scraper, Instant.parse("2024-01-01T12:00:00Z")));

        mockMvc.perform(get("/api/system/state").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scraper.healthy").value(false))
                .andExpect(jsonPath("$.scraper.lastRunSuccess").value(false))
                .andExpect(jsonPath("$.scraper.totalRuns").value(0))
                .andExpect(jsonPath("$.scraper.endpoints").isEmpty());
    }
}
