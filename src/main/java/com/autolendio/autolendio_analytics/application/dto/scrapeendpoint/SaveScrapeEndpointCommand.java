package com.autolendio.autolendio_analytics.application.dto.scrapeendpoint;

import lombok.Builder;

@Builder
public record SaveScrapeEndpointCommand(
        Long id,
        String url,
        String make,
        String model,
        boolean active
) {}
