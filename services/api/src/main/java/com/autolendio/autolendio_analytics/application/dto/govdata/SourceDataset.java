package com.autolendio.autolendio_analytics.application.dto.govdata;

import java.time.Instant;
import java.util.List;

/** One dataset as listed by data.egov.bg: its name/description plus the resources (tables) it carries. */
public record SourceDataset(
        String uri,
        String name,
        String description,
        Instant updatedAt,
        List<SourceResource> resources
) {
    public record SourceResource(String uri, String name) {
    }
}
