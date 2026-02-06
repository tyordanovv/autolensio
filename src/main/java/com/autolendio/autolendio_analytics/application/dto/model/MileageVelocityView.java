package com.autolendio.autolendio_analytics.application.dto.model;

public record MileageVelocityView(
        String mileageRange,
        Long soldUnits,
        Double avgDaysToSell
) {}