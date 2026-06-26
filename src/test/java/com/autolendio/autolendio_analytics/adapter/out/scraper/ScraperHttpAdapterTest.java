package com.autolendio.autolendio_analytics.adapter.out.scraper;

import com.autolendio.autolendio_analytics.application.dto.system.EndpointState;
import com.autolendio.autolendio_analytics.application.dto.system.ScraperState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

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
                          "healthy": true,
                          "lastRunSuccess": true,
                          "lastRunEnd": "2024-01-01T10:00:00Z",
                          "nextRunScheduled": "2024-01-01T11:00:00Z",
                          "totalRuns": 42,
                          "failedRuns": 1,
                          "endpoints": [
                            {"endpointId": "cars", "successCount": 100, "failureCount": 2, "lastDurationSeconds": 3.5}
                          ]
                        }
                        """, MediaType.APPLICATION_JSON));

        ScraperState state = adapter.fetchState();

        assertTrue(state.healthy());
        assertTrue(state.lastRunSuccess());
        assertEquals(42, state.totalRuns());
        assertEquals(1, state.failedRuns());
        assertEquals(1, state.endpoints().size());
        assertEquals("cars", state.endpoints().getFirst().endpointId());
    }

    @Test
    void shouldReturnUnhealthyStateWhenScraperIsUnreachable() {
        server.expect(requestTo("http://localhost:8080/metrics"))
                .andRespond(withException(new java.net.ConnectException("Connection refused")));

        ScraperState state = adapter.fetchState();

        assertFalse(state.healthy());
        assertFalse(state.lastRunSuccess());
        assertNull(state.lastRunEnd());
        assertNull(state.nextRunScheduled());
        assertEquals(0, state.totalRuns());
        assertEquals(0, state.failedRuns());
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
