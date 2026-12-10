package com.autolendio.autolendio_analytics.application.dto.govdata;

import java.util.List;

/**
 * National context on the "Пазарни сигнали" screen. Stored with the run that computed it, so the screen
 * shows one consistent as-of date.
 *
 * @param seasonal       twelve factors, January first, or empty with too little history to average
 * @param seasonalYears  how many years of history the factors average over
 */
public record MarketTrendsView(List<SeasonalFactor> seasonal, int seasonalYears, List<MixTile> mix) {

    public static MarketTrendsView empty() {
        return new MarketTrendsView(List.of(), 0, List.of());
    }
}
