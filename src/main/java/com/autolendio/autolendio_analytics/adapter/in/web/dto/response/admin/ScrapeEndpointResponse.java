package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.admin;

import com.autolendio.autolendio_analytics.application.dto.scrapeendpoint.ScrapeEndpointView;
import lombok.Builder;

import java.time.Instant;

@Builder
public record ScrapeEndpointResponse(
        Long id,
        String url,
        String make,
        String model,
        boolean active,
        boolean hasMatchingGeneration,
        Instant createdAt
) {
    public static ScrapeEndpointResponse from(ScrapeEndpointView view) {
        return ScrapeEndpointResponse.builder()
                .id(view.id())
                .url(view.url())
                .make(view.make())
                .model(view.model())
                .active(view.active())
                .hasMatchingGeneration(view.hasMatchingGeneration())
                .createdAt(view.createdAt())
                .build();
    }
}
