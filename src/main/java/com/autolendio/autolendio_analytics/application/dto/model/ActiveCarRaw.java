package com.autolendio.autolendio_analytics.application.dto.model;

import java.math.BigDecimal;

/**
 * One active listing. Supplies asking-price context and active counts only —
 * active listings never feed days-to-sell.
 */
public record ActiveCarRaw(
        String engine,
        String gearbox,
        Integer km,
        BigDecimal lastPrice
) {}
