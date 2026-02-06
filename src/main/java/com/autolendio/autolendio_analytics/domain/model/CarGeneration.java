package com.autolendio.autolendio_analytics.domain.model;

public record CarGeneration(
        String make,
        String model,
        String generationName,
        Integer startYear,
        Integer endYear
) {}