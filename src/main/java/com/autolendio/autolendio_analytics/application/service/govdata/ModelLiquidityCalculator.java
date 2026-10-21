package com.autolendio.autolendio_analytics.application.service.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.ListingObservation;
import com.autolendio.autolendio_analytics.application.dto.govdata.ModelLiquidity;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Per-model liquidity from listing observations, on the definitions the 2026-07 research validated the signal
 * rules with (04-data-findings, gcommon.liquidity): STR90, months-of-supply, stale share and a left-truncated
 * Kaplan–Meier P30 over every listing since the model's coverage start.
 */
final class ModelLiquidityCalculator {

    static final int STALE_AFTER_DAYS = 90;
    private static final double SOLD_WINDOW_DAYS = 90.0;

    private ModelLiquidityCalculator() {
    }

    /** Keyed by {@link #key(String, String)}; iteration order follows the observations. */
    static Map<String, ModelLiquidity> byModel(List<ListingObservation> observations) {
        Map<String, List<ListingObservation>> grouped = new LinkedHashMap<>();
        for (ListingObservation o : observations) {
            grouped.computeIfAbsent(key(o.make(), o.model()), k -> new ArrayList<>()).add(o);
        }
        Map<String, ModelLiquidity> out = new LinkedHashMap<>();
        grouped.forEach((key, rows) -> out.put(key, liquidity(rows)));
        return out;
    }

    static ModelLiquidity liquidity(List<ListingObservation> rows) {
        int n = rows.size();
        double[] durations = new double[n];
        boolean[] events = new boolean[n];
        double[] entries = new double[n];
        int sold90 = 0;
        int active = 0;
        int stale = 0;
        for (int i = 0; i < n; i++) {
            ListingObservation o = rows.get(i);
            durations[i] = o.durationDays();
            events[i] = o.sold();
            entries[i] = o.entryDays();
            if (o.soldInWindow()) {
                sold90++;
            }
            if (!o.sold()) {
                active++;
                if (o.durationDays() > STALE_AFTER_DAYS) {
                    stale++;
                }
            }
        }
        KaplanMeier.Estimate p30 = KaplanMeier.probabilityBy(durations, events, entries, 30);
        ListingObservation first = rows.get(0);
        return new ModelLiquidity(
                first.make(), first.model(), sold90, active,
                sold90 + active == 0 ? null : 100.0 * sold90 / (sold90 + active),
                100.0 * p30.probability(),
                100.0 * p30.standardError(),
                sold90 == 0 ? Double.POSITIVE_INFINITY : active / (sold90 / SOLD_WINDOW_DAYS),
                active == 0 ? null : 100.0 * stale / active,
                first.coverageStart());
    }

    static String key(String make, String model) {
        return make.toLowerCase(Locale.ROOT) + "|" + model.toLowerCase(Locale.ROOT);
    }
}
