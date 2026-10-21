package com.autolendio.autolendio_analytics.application.dto.govdata;

import java.math.BigDecimal;

/** @param seriesKey the non-time, non-geo dimensions as "dim=code;dim=code", sorted by dimension name */
public record EurostatObservation(
        String dataset,
        String geo,
        String seriesKey,
        String seriesLabel,
        String period,
        BigDecimal value
) {
}
