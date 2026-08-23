package com.autolendio.autolendio_analytics.application.dto.comparables;

/**
 * How long one car has been on the market relative to the live listings it competes with.
 *
 * <p>Everything here is derived from the <em>active</em> age distribution, never from
 * sold days-to-sell. Those answer different questions and only one of them is calibrated
 * for a car that has not sold — see {@code MarketAgingResolver} for the measurements.
 *
 * @param daysListed        the car's own age in days; null when its listing date is unknown
 * @param agePercentile     share of live comparable listings that have been up no longer
 *                          than this car, 0-100. 90 means only a tenth of the competition
 *                          has sat longer. Null when {@code daysListed} is null
 * @param medianDaysListed  what a typical live listing in this slice has already sat
 * @param slowDaysListed    the {@link Verdict#SLOW} cut in days — the slice's p75 age
 * @param stuckDaysListed   the {@link Verdict#STUCK} cut in days — the slice's p90 age
 * @param sampleSize        live listings the distribution was measured over
 * @param verdict           never null; {@link Verdict#UNKNOWN} when the sample was too thin
 *                          or the car's own age is unknown
 */
public record MarketAging(
        Integer daysListed,
        Integer agePercentile,
        Integer medianDaysListed,
        Integer slowDaysListed,
        Integer stuckDaysListed,
        int sampleSize,
        Verdict verdict
) {

    public enum Verdict {
        /** Newer than the typical live listing — below the slice's median age. */
        FRESH,
        /** Past the median but inside the normal spread. Most of the market sits here. */
        NORMAL,
        /** Older than roughly three quarters of the competition. */
        SLOW,
        /** In the oldest tenth of the slice — the listing is not moving. */
        STUCK,
        /** Not enough live comparables, or the car's own listing date is unknown. */
        UNKNOWN
    }

    public static MarketAging unknown(Integer daysListed, int sampleSize) {
        return new MarketAging(daysListed, null, null, null, null, sampleSize, Verdict.UNKNOWN);
    }

    /** True for the two verdicts worth surfacing as a warning. */
    public boolean longStayer() {
        return verdict == Verdict.SLOW || verdict == Verdict.STUCK;
    }
}
