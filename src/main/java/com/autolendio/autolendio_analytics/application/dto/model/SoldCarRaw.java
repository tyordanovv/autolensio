package com.autolendio.autolendio_analytics.application.dto.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SoldCarRaw(
        String engine,
        String gearbox,
        Integer km,
        BigDecimal lastPrice,
        LocalDate listingCreatedAt,
        LocalDate soldDate
) {}
