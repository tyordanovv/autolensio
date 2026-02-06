package com.autolendio.autolendio_analytics.adapter.in.web.dto.response;

public record CarGenerationResponse(
        String make,
        String model,
        String generation,
        Integer startYear,
        Integer endYear
) {}