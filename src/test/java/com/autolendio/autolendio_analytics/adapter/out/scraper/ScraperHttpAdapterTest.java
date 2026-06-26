package com.autolendio.autolendio_analytics.adapter.out.scraper;

import com.autolendio.autolendio_analytics.application.dto.system.ScraperState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class ScraperHttpAdapterTest {

    private MockRestServiceServer server;
    private ScraperHttpAdapter adapter;

    @BeforeEach
    void setUp() {
        var restClientBuilder = RestClient.builder().baseUrl("http://localhost:8080");
        server = MockRestServiceServer.bindTo(restClientBuilder).build();
        adapter = new ScraperHttpAdapter(restClientBuilder);
    }

    @Test
    void shouldReturnScraperStateWhenReachable() {
        server.expect(requestTo("http://localhost:8080/metrics"))
                .andRespond(withSuccess("""
                        {
                          "endpoints": {},
                          "last_run": {
                            "duration_seconds": 3.5,
                            "end": "2024-01-01T10:00:00Z",
                            "error": null,
                            "start": "2024-01-01T09:59:56Z",
                            "success": true
                          },
                          "latest_results": [],
                          "lifetime_stats": {
                            "failed_runs": 1,
                            "success_rate": 0.97,
                            "successful_runs": 41,
                            "total_runs": 42
                          },
                          "next_run_scheduled": "2024-01-01T11:00:00Z"
                        }
                        """, MediaType.APPLICATION_JSON));

        ScraperState state = adapter.fetchState();

        assertTrue(state.healthy());
        assertTrue(state.lastRun().success());
        assertEquals("2024-01-01T10:00:00Z", state.lastRun().end());
        assertEquals(3.5, state.lastRun().durationSeconds());
        assertEquals(42, state.lifetimeStats().totalRuns());
        assertEquals(1, state.lifetimeStats().failedRuns());
        assertEquals(41, state.lifetimeStats().successfulRuns());
        assertEquals(0.97, state.lifetimeStats().successRate());
        assertEquals("2024-01-01T11:00:00Z", state.nextRunScheduled());
        assertTrue(state.endpoints().isEmpty());
        assertTrue(state.latestResults().isEmpty());
    }

    @Test
    void shouldComputeUnhealthyWhenLastRunFailed() {
        server.expect(requestTo("http://localhost:8080/metrics"))
                .andRespond(withSuccess("""
                        {
                          "endpoints": {},
                          "last_run": {
                            "duration_seconds": null,
                            "end": null,
                            "error": null,
                            "start": null,
                            "success": false
                          },
                          "latest_results": [],
                          "lifetime_stats": {
                            "failed_runs": 0,
                            "success_rate": 0,
                            "successful_runs": 0,
                            "total_runs": 0
                          },
                          "next_run_scheduled": "2026-06-27T00:24:00+03:00"
                        }
                        """, MediaType.APPLICATION_JSON));

        ScraperState state = adapter.fetchState();

        assertFalse(state.healthy());
        assertFalse(state.lastRun().success());
        assertNull(state.lastRun().end());
        assertEquals(0, state.lifetimeStats().totalRuns());
    }

    @Test
    void shouldReturnUnhealthyStateWhenScraperIsUnreachable() {
        server.expect(requestTo("http://localhost:8080/metrics"))
                .andRespond(withException(new java.net.ConnectException("Connection refused")));

        ScraperState state = adapter.fetchState();

        assertFalse(state.healthy());
        assertFalse(state.lastRun().success());
        assertNull(state.lastRun().end());
        assertNull(state.nextRunScheduled());
        assertEquals(0, state.lifetimeStats().totalRuns());
        assertEquals(0, state.lifetimeStats().failedRuns());
        assertTrue(state.endpoints().isEmpty());
    }

    @Test
    void shouldReturnUnhealthyStateOnServerError() {
        server.expect(requestTo("http://localhost:8080/metrics"))
                .andRespond(withServerError());

        ScraperState state = adapter.fetchState();

        assertFalse(state.healthy());
        assertTrue(state.endpoints().isEmpty());
    }
}
