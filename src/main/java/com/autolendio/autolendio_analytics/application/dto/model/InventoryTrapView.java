package com.autolendio.autolendio_analytics.application.dto.model;

public record InventoryTrapView(
        String make,
        String model,
        String computedGeneration,
        Long active,
        Double avgDaysToSell
) {}