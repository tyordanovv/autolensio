package com.autolendio.autolendio_analytics.application.dto.dashboard;

public record CarGenerationDto(
        String generation,
        Integer startYear,
        Integer endYear,
        boolean active,
        String imageUrl
) {}
