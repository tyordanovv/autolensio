package com.autolendio.autolendio_analytics.application.dto.model;


public record PriceVelocityView(
        String priceBucket,
        Long soldUnits,
        Double avgDaysToSell
) {}