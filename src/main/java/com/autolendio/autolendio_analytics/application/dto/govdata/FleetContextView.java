package com.autolendio.autolendio_analytics.application.dto.govdata;

import java.util.List;

/** Eurostat passenger-car fleet structure for Bulgaria, next to the EU where Eurostat publishes an EU figure. */
public record FleetContextView(String period, List<FleetShare> age, List<FleetShare> fuel) {

    /** @param euPct null when Eurostat has no EU-27 aggregate for that series and year */
    public record FleetShare(String label, double bgPct, Double euPct) {
    }
}
