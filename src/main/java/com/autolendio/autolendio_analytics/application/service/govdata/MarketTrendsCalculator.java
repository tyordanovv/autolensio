package com.autolendio.autolendio_analytics.application.service.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.DimensionCount;
import com.autolendio.autolendio_analytics.application.dto.govdata.SeasonalFactor;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * National context for "Пазарни тенденции": the seasonal calendar of used imports and the fuel/age mix shares.
 *
 * <p>The calendar is the plain ratio of each month to its centred 12-month moving average, averaged per calendar
 * month: what a dealer actually experiences, not working-day adjusted. Across 2021–2026 that pattern was stable
 * year to year (July–August about +16%, February −12%, December −8% raw), which is what makes it worth a tip.
 */
final class MarketTrendsCalculator {

    /** Each calendar month needs at least this many yearly ratios before the calendar is shown. */
    static final int MIN_SEASONAL_YEARS = 2;

    record Seasonality(List<SeasonalFactor> factors, int years) {
    }

    private MarketTrendsCalculator() {
    }

    /**
     * @param monthly used first registrations per single month (bridged multi-month rows already left out);
     *                a month missing from the map breaks every moving average that would span it
     */
    static Seasonality seasonality(Map<LocalDate, Long> monthly) {
        List<List<Double>> ratios = new ArrayList<>();
        for (int m = 0; m < 12; m++) {
            ratios.add(new ArrayList<>());
        }
        for (LocalDate month : monthly.keySet()) {
            Double ma = centredAverage(monthly, month);
            if (ma != null && ma > 0) {
                ratios.get(month.getMonthValue() - 1).add(monthly.get(month) / ma);
            }
        }
        int years = ratios.stream().mapToInt(List::size).min().orElse(0);
        if (years < MIN_SEASONAL_YEARS) {
            return new Seasonality(List.of(), years);
        }
        double[] mean = new double[12];
        double total = 0;
        for (int m = 0; m < 12; m++) {
            mean[m] = ratios.get(m).stream().mapToDouble(Double::doubleValue).average().orElse(1);
            total += mean[m];
        }
        double scale = 12 / total;
        List<SeasonalFactor> factors = new ArrayList<>();
        for (int m = 0; m < 12; m++) {
            factors.add(new SeasonalFactor(m + 1, Math.round(mean[m] * scale * 1000) / 1000.0));
        }
        return new Seasonality(factors, years);
    }

    /** 2×12 centred moving average, or null unless all 13 months around {@code month} are present. */
    private static Double centredAverage(Map<LocalDate, Long> monthly, LocalDate month) {
        double sum = 0;
        for (int k = -6; k <= 6; k++) {
            Long v = monthly.get(month.plusMonths(k));
            if (v == null) {
                return null;
            }
            sum += (k == -6 || k == 6) ? v / 2.0 : v;
        }
        return sum / 12;
    }

    /** Share (percent) of the rows whose fuel falls in {@code group}, over all used rows; null with no rows. */
    static Double fuelShare(List<DimensionCount> usedByFuel, String group) {
        long total = 0;
        long part = 0;
        for (DimensionCount row : usedByFuel) {
            total += row.registrations();
            if (GovMarketQueryService.fuelGroup(row.dimension()).equals(group)) {
                part += row.registrations();
            }
        }
        return total == 0 ? null : round1(100.0 * part / total);
    }

    /**
     * Share (percent) of used imports older than 10 years. AGE has no new/used split, but its "до 6 мес." band
     * matches NEW registrations to within ~800 a year, so the older bands are the used-import age mix.
     * Null unless the window has at least two used bands: МВР's 2021 headers parse into a single band.
     */
    static Double over10Share(List<DimensionCount> ageRows) {
        long used = 0;
        long over10 = 0;
        java.util.Set<String> bands = new java.util.HashSet<>();
        for (DimensionCount row : ageRows) {
            String band = row.dimension().toLowerCase(Locale.ROOT);
            if (band.startsWith("до 6")) {
                continue;
            }
            bands.add(band);
            used += row.registrations();
            if (band.contains("над 10")) {
                over10 += row.registrations();
            }
        }
        return used == 0 || bands.size() < 2 ? null : round1(100.0 * over10 / used);
    }

    private static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
