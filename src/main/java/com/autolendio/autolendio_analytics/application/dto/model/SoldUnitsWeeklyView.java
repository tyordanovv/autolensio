package com.autolendio.autolendio_analytics.application.dto.model;

import java.time.LocalDate;

/**
 * Completed sales per ISO week ({@code weekStart} = Monday). Weekly, not daily —
 * daily granularity is noise at current volumes.
 */
public record SoldUnitsWeeklyView(
        LocalDate weekStart,
        long soldUnits
) {}
