package com.autolendio.autolendio_analytics.application.dto.model;

import com.autolendio.autolendio_analytics.domain.model.analytics.ConfigStatsView;

/**
 * Per fuel-type/gearbox slice of the detail page. Stats carry the full canonical
 * block (median + IQR, confidence, RED⇒null gating) — the old
 * listingsCount/avgPrice/avgDaysOnMarket fields are gone on purpose.
 */
public record FuelGearboxStatsView(
        String fuelType,
        String gearbox,
        ConfigStatsView stats
) {}
