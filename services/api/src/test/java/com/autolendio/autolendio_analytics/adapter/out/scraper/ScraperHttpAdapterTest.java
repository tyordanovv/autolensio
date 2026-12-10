package com.autolendio.autolendio_analytics.adapter.out.scraper;

import com.autolendio.autolendio_analytics.application.dto.scraper.ScraperRunAccepted;
import com.autolendio.autolendio_analytics.application.dto.scraper.StartScrapeRunCommand;
import com.autolendio.autolendio_analytics.application.dto.system.ScraperRunState;
import com.autolendio.autolendio_analytics.application.dto.system.ScraperRunStatus;
import com.autolendio.autolendio_analytics.application.dto.system.ScraperState;
import com.autolendio.autolendio_analytics.domain.exception.system.ScraperBusyException;
import com.autolendio.autolendio_analytics.domain.exception.system.ScraperSelectionNotFoundException;
import com.autolendio.autolendio_analytics.domain.exception.system.ScraperUnavailableException;
import com.autolendio.autolendio_analytics.support.LogCapture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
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

    // ── /metrics ────────────────────────────────────────────────────────────

    @Test
    void shouldLogOnlyTheChangeOfReachability() {
        server.expect(requestTo("http://localhost:8080/metrics")).andRespond(withServerError());
        server.expect(requestTo("http://localhost:8080/metrics")).andRespond(withServerError());
        server.expect(requestTo("http://localhost:8080/metrics"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://localhost:8080/metrics"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        try (LogCapture logs = LogCapture.of(ScraperHttpAdapter.class)) {
            adapter.fetchState();
            adapter.fetchState();
            adapter.fetchState();
            adapter.fetchState();

            List<String> visible = logs.visibleMessages();
            assertEquals(2, visible.size(), visible::toString);
            assertTrue(visible.get(0).startsWith("Scraper became unreachable"), visible.get(0));
            assertEquals("Scraper is reachable again", visible.get(1));
        }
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

    // ── POST /run ───────────────────────────────────────────────────────────

    @Test
    void shouldStartRunForSingleModel() {
        server.expect(requestTo("http://localhost:8080/run"))
                .andExpect(method(org.springframework.http.HttpMethod.POST))
                .andExpect(content().json("""
                        {"make": "BMW", "model": "X3"}
                        """))
                .andRespond(withStatus(HttpStatus.ACCEPTED).body("""
                        {"status":"started","run_id":"20260714T120000","endpoints":1,"targets":["BMW X3"]}
                        """).contentType(MediaType.APPLICATION_JSON));

        ScraperRunAccepted accepted = adapter.startRun(new StartScrapeRunCommand(List.of("BMW"), "X3"));

        assertEquals("20260714T120000", accepted.runId());
        assertEquals(1, accepted.endpoints());
        assertEquals(List.of("BMW X3"), accepted.targets());
    }

    @Test
    void shouldSendEmptyBodyForFullRun() {
        server.expect(requestTo("http://localhost:8080/run"))
                .andExpect(content().json("{}"))
                .andRespond(withStatus(HttpStatus.ACCEPTED).body("""
                        {"status":"started","run_id":"20260714T120000","endpoints":139,"targets":[]}
                        """).contentType(MediaType.APPLICATION_JSON));

        ScraperRunAccepted accepted = adapter.startRun(new StartScrapeRunCommand(List.of(), null));

        assertEquals(139, accepted.endpoints());
    }

    @Test
    void shouldSendMakesArrayForMultiMakeSelection() {
        server.expect(requestTo("http://localhost:8080/run"))
                .andExpect(content().json("""
                        {"makes": ["BMW", "Audi"]}
                        """))
                .andRespond(withStatus(HttpStatus.ACCEPTED).body("""
                        {"status":"started","run_id":"r1","endpoints":12,"targets":["BMW X3"]}
                        """).contentType(MediaType.APPLICATION_JSON));

        ScraperRunAccepted accepted = adapter.startRun(new StartScrapeRunCommand(List.of("BMW", "Audi"), null));

        assertEquals(12, accepted.endpoints());
    }

    @Test
    void shouldThrowBusyWithCurrentRunWhenAnotherRunIsInProgress() {
        server.expect(requestTo("http://localhost:8080/run"))
                .andRespond(withStatus(HttpStatus.CONFLICT).body("""
                        {
                          "status": "busy",
                          "current_run": {
                            "run_id": "20260714T212500",
                            "status": "running",
                            "targets": ["BMW X3"],
                            "started_at": "2026-07-14T21:25:00",
                            "completed_at": null,
                            "duration_seconds": 41.2,
                            "error": null,
                            "totals": {"endpoints": 1, "failed_endpoints": 0, "listings": 26,
                                       "new_listings": 0, "updated_listings": 1},
                            "results": []
                          }
                        }
                        """).contentType(MediaType.APPLICATION_JSON));

        ScraperBusyException thrown = assertThrows(ScraperBusyException.class,
                () -> adapter.startRun(new StartScrapeRunCommand(List.of("BMW"), "X3")));

        assertEquals(ScraperRunStatus.RUNNING, thrown.currentRun().status());
        assertEquals("20260714T212500", thrown.currentRun().runId());
        assertEquals(List.of("BMW X3"), thrown.currentRun().targets());
        assertEquals(26, thrown.currentRun().totals().listings());
    }

    @Test
    void shouldThrowSelectionNotFoundWhenNoEndpointMatches() {
        server.expect(requestTo("http://localhost:8080/run"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).body("""
                        {"status":"no_match","requested":{"make":"Lada"},"error":"no active endpoint for make 'Lada'"}
                        """).contentType(MediaType.APPLICATION_JSON));

        ScraperSelectionNotFoundException thrown = assertThrows(ScraperSelectionNotFoundException.class,
                () -> adapter.startRun(new StartScrapeRunCommand(List.of("Lada"), null)));

        assertEquals("no active endpoint for make 'Lada'", thrown.getMessage());
    }

    @Test
    void shouldThrowIllegalArgumentWhenScraperRejectsSelection() {
        server.expect(requestTo("http://localhost:8080/run"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).body("""
                        {"error":"'model' requires exactly one 'make'"}
                        """).contentType(MediaType.APPLICATION_JSON));

        IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
                () -> adapter.startRun(new StartScrapeRunCommand(List.of("BMW"), "X3")));

        assertEquals("'model' requires exactly one 'make'", thrown.getMessage());
    }

    // 503/401 are our deployment being wrong, not the admin's request — they must not look like a
    // caller error.
    @Test
    void shouldThrowUnavailableWhenManualRunsAreNotEnabled() {
        server.expect(requestTo("http://localhost:8080/run"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE).body("""
                        {"error":"manual runs are not enabled"}
                        """).contentType(MediaType.APPLICATION_JSON));

        assertThrows(ScraperUnavailableException.class,
                () -> adapter.startRun(new StartScrapeRunCommand(List.of(), null)));
    }

    @Test
    void shouldThrowUnavailableWhenTokenIsRejected() {
        server.expect(requestTo("http://localhost:8080/run"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED).body("""
                        {"error":"unauthorized"}
                        """).contentType(MediaType.APPLICATION_JSON));

        assertThrows(ScraperUnavailableException.class,
                () -> adapter.startRun(new StartScrapeRunCommand(List.of(), null)));
    }

    @Test
    void shouldThrowUnavailableWhenScraperIsUnreachableOnStart() {
        server.expect(requestTo("http://localhost:8080/run"))
                .andRespond(withException(new java.net.ConnectException("Connection refused")));

        assertThrows(ScraperUnavailableException.class,
                () -> adapter.startRun(new StartScrapeRunCommand(List.of(), null)));
    }

    // ── GET /run ────────────────────────────────────────────────────────────

    @Test
    void shouldReturnRunningRunState() {
        server.expect(requestTo("http://localhost:8080/run"))
                .andRespond(withSuccess("""
                        {
                          "run_id": "20260714T120000",
                          "status": "running",
                          "targets": ["BMW X3"],
                          "started_at": "2026-07-14T12:00:00",
                          "completed_at": null,
                          "duration_seconds": 41.2,
                          "error": null,
                          "totals": {"endpoints": 1, "failed_endpoints": 0, "listings": 26,
                                     "new_listings": 0, "updated_listings": 1},
                          "results": [
                            {"endpoint_id": "BMW_X3", "brand": "BMW", "model": "X3",
                             "success": true, "listings_count": 26, "new_listings": 0,
                             "updated_listings": 1, "duration_seconds": 12.4, "error": null}
                          ]
                        }
                        """, MediaType.APPLICATION_JSON));

        ScraperRunState state = adapter.fetchRunState();

        assertEquals(ScraperRunStatus.RUNNING, state.status());
        assertTrue(state.isRunning());
        assertEquals("20260714T120000", state.runId());
        assertEquals("2026-07-14T12:00:00", state.startedAt());
        assertEquals(41.2, state.durationSeconds());
        assertEquals(1, state.totals().endpoints());
        assertEquals(26, state.totals().listings());
        assertEquals(1, state.results().size());

        ScraperRunState.EndpointResult result = state.results().getFirst();
        assertEquals("BMW_X3", result.endpointId());
        assertEquals("BMW", result.brand());
        assertTrue(result.success());
        assertEquals(26, result.listingsCount());
        assertEquals(12.4, result.durationSeconds());
    }

    @Test
    void shouldReturnIdleRunState() {
        server.expect(requestTo("http://localhost:8080/run"))
                .andRespond(withSuccess("""
                        {"run_id": null, "status": "idle", "targets": [], "started_at": null,
                         "completed_at": null, "duration_seconds": null, "error": null,
                         "totals": {"endpoints": 0, "failed_endpoints": 0, "listings": 0,
                                    "new_listings": 0, "updated_listings": 0},
                         "results": []}
                        """, MediaType.APPLICATION_JSON));

        ScraperRunState state = adapter.fetchRunState();

        assertEquals(ScraperRunStatus.IDLE, state.status());
        assertFalse(state.isRunning());
        assertTrue(state.results().isEmpty());
    }

    // An unreachable scraper is UNAVAILABLE, never IDLE — otherwise the admin UI would offer a
    // "Start run" button that can only fail.
    @Test
    void shouldReportUnavailableRatherThanIdleWhenScraperIsUnreachable() {
        server.expect(requestTo("http://localhost:8080/run"))
                .andRespond(withException(new java.net.ConnectException("Connection refused")));

        ScraperRunState state = adapter.fetchRunState();

        assertEquals(ScraperRunStatus.UNAVAILABLE, state.status());
        assertNotEquals(ScraperRunStatus.IDLE, state.status());
        assertFalse(state.isRunning());
        assertNull(state.runId());
    }
}
