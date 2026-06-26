package com.autolendio.autolendio_analytics.application.service.system;

import com.autolendio.autolendio_analytics.application.dto.system.ScraperState;
import com.autolendio.autolendio_analytics.application.dto.system.SystemStateDto;
import com.autolendio.autolendio_analytics.domain.port.out.ScraperMetricsPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SystemStateServiceTest {

    @Mock
    private ScraperMetricsPort scraperMetricsPort;

    @InjectMocks
    private SystemStateService service;

    @Test
    void shouldReturnScraperStateAndServerTime() {
        ScraperState scraperState = new ScraperState(true, true, "2024-01-01T10:00:00Z", "2024-01-01T11:00:00Z", 10, 0, List.of());
        when(scraperMetricsPort.fetchState()).thenReturn(scraperState);

        SystemStateDto result = service.getCurrentState();

        assertEquals(scraperState, result.scraper());
        assertNotNull(result.serverTime());
    }

    @Test
    void shouldReturnUnhealthyScraperStateWhenPortReturnsUnhealthy() {
        ScraperState unhealthy = new ScraperState(false, false, null, null, 0, 0, List.of());
        when(scraperMetricsPort.fetchState()).thenReturn(unhealthy);

        SystemStateDto result = service.getCurrentState();

        assertFalse(result.scraper().healthy());
        assertTrue(result.scraper().endpoints().isEmpty());
        assertNotNull(result.serverTime());
    }
}
