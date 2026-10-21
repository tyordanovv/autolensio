package com.autolendio.autolendio_analytics.application.dto.govdata;

import java.time.LocalDate;
import java.util.List;

/**
 * Official first registrations for one catalog car model, summed over every МВР spelling mapped to it.
 * Model level only: the registry carries no generation or model year.
 *
 * @param usedYoyPct last 12 months of used imports against the 12 before, in percent; null without a full prior year
 * @param usedRank   position among all mapped car models by used registrations over the last 12 months (1 = most)
 * @param aliasCount how many raw МВР spellings feed these numbers
 */
public record ModelRegistrationsView(
        String make,
        String model,
        LocalDate latestMonth,
        List<MonthPoint> months,
        long newLast12,
        long usedLast12,
        Integer usedYoyPct,
        Integer usedRank,
        int rankedModels,
        List<ShareView> fuelMix,
        List<ShareView> powerMix,
        List<ShareView> regions,
        int aliasCount,
        String source
) {
}
