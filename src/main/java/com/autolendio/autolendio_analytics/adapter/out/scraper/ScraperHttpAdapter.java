package com.autolendio.autolendio_analytics.adapter.out.scraper;

import com.autolendio.autolendio_analytics.application.dto.system.ScraperState;
import com.autolendio.autolendio_analytics.domain.port.out.ScraperMetricsPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;

@Component
public class ScraperHttpAdapter implements ScraperMetricsPort {

    private static final Logger log = LoggerFactory.getLogger(ScraperHttpAdapter.class);

    private final RestClient restClient;

    public ScraperHttpAdapter() {
        this(RestClient.builder().baseUrl("http://localhost:8080"));
    }

    ScraperHttpAdapter(RestClient.Builder builder) {
        this.restClient = builder.build();
    }

    @Override
    public ScraperState fetchState() {
        try {
            return restClient.get()
                    .uri("/metrics")
                    .retrieve()
                    .body(ScraperState.class);
        } catch (Exception e) {
            log.debug("Scraper unreachable: {}", e.getMessage());
            return new ScraperState(false, false, null, null, 0, 0, List.of());
        }
    }
}