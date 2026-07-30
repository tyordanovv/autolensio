package com.autolendio.autolendio_analytics.application.dto.scrapeendpoint;

import com.autolendio.autolendio_analytics.domain.model.admin.ScrapeEndpoint;
import lombok.Builder;

import java.time.Instant;

@Builder
public record ScrapeEndpointView(
        Long id,
        String url,
        String make,
        String model,
        boolean active,
        boolean hasMatchingGeneration,
        Instant createdAt
) {
    public static ScrapeEndpointView from(ScrapeEndpoint endpoint, boolean hasMatchingGeneration) {
        return ScrapeEndpointView.builder()
                .id(endpoint.getId())
                .url(endpoint.getUrl())
                .make(endpoint.getMake())
                .model(endpoint.getModel())
                .active(endpoint.isActive())
                .hasMatchingGeneration(hasMatchingGeneration)
                .createdAt(endpoint.getCreatedAt())
                .build();
    }
}
