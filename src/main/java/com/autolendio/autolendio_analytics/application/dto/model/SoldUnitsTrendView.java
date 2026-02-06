package com.autolendio.autolendio_analytics.application.dto.model;

import java.time.LocalDate;

public record SoldUnitsTrendView(
        LocalDate date,
        Long soldUnits
) {}