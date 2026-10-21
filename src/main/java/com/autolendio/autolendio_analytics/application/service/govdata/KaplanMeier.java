package com.autolendio.autolendio_analytics.application.service.govdata;

import java.util.Arrays;

/**
 * Kaplan–Meier P(sold within t days) with left truncation: the estimator behind every P30 in market signals.
 *
 * <p>Live listings are censored at their age so far, so the cars that never sell still count, which is what a
 * sold-only median cannot do (it showed Honda Civic at 28 days while half its listings never sold). A listing
 * that was already up when the scraper started covering its model is only observable because it survived that
 * long, so it enters the risk set at that age, not at day 0. Port of {@code gcommon.km_p} from the 2026-07
 * research, which was itself checked against the liquidity study's estimator.
 */
final class KaplanMeier {

    /** P(T ≤ t) and its Greenwood standard error, both as fractions. */
    record Estimate(double probability, double standardError) {
    }

    private KaplanMeier() {
    }

    /**
     * @param durations days to sale, or days listed so far for censored rows; clipped to at least 0.5
     * @param events    true for a sale
     * @param entries   age at which the listing became observable; capped just below its duration
     */
    static Estimate probabilityBy(double[] durations, boolean[] events, double[] entries, double t) {
        int n = durations.length;
        double[] dur = new double[n];
        double[] entry = new double[n];
        int eventCount = 0;
        for (int i = 0; i < n; i++) {
            dur[i] = Math.max(0.5, durations[i]);
            entry[i] = Math.max(0, Math.min(entries[i], dur[i] - 0.25));
            if (events[i]) {
                eventCount++;
            }
        }
        double[] eventDurations = new double[eventCount];
        for (int i = 0, k = 0; i < n; i++) {
            if (events[i]) {
                eventDurations[k++] = dur[i];
            }
        }
        double[] sortedDur = dur.clone();
        double[] sortedEntry = entry.clone();
        Arrays.sort(sortedDur);
        Arrays.sort(sortedEntry);
        Arrays.sort(eventDurations);

        double survival = 1.0;
        double greenwood = 0.0;
        int i = 0;
        while (i < eventDurations.length && eventDurations[i] <= t) {
            double u = eventDurations[i];
            int d = 0;
            while (i < eventDurations.length && eventDurations[i] == u) {
                d++;
                i++;
            }
            // At risk at u: entered before u and still listed at u.
            int atRisk = (n - lowerBound(sortedDur, u)) - (n - lowerBound(sortedEntry, u));
            if (atRisk > 0) {
                survival *= 1.0 - (double) d / atRisk;
                if (atRisk > d) {
                    greenwood += (double) d / ((double) atRisk * (atRisk - d));
                }
            }
        }
        return new Estimate(1.0 - survival, survival * Math.sqrt(greenwood));
    }

    /** First index whose value is ≥ {@code key}. */
    private static int lowerBound(double[] sorted, double key) {
        int lo = 0;
        int hi = sorted.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (sorted[mid] < key) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }
}
