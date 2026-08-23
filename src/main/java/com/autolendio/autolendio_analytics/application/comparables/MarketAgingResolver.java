package com.autolendio.autolendio_analytics.application.comparables;

import com.autolendio.autolendio_analytics.application.dto.comparables.MarketAging;
import com.autolendio.autolendio_analytics.application.dto.model.ActiveCarRaw;
import com.autolendio.autolendio_analytics.application.util.PercentileMath;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Decides whether one car has been sitting too long, by ranking its listing age against the
 * <em>live</em> listings it competes with. The third shared comparables component, alongside
 * {@link ComparableSliceResolver} (which population) and {@link MarketPriceBandResolver}
 * (what it is worth).
 *
 * <h2>Why the live pool and not sold days-to-sell</h2>
 *
 * The obvious threshold — "flag it once it outlasts the slice's sold p75" — does not work,
 * and the production data says so plainly. Sold days-to-sell is survivorship-biased: cars
 * that never sold are by construction absent from it, and the delete-and-repost churn
 * documented in {@code CLAUDE.md} resets listing clocks, biasing it down further. Measured
 * over the 2026-07-07 snapshot, flagging active listings against their own model's sold p75
 * lit up <b>44.3%</b> of live inventory — no better than the flat 90-day cut it replaced
 * (46.3%). A warning that fires on nearly half the market carries no information.
 *
 * <p>Ranking within the live age distribution is self-calibrating instead: the p75 cut flags
 * a quarter and the p90 cut a tenth, by construction, for every slice.
 *
 * <h2>Why the grain stops at the slice</h2>
 *
 * Per-model normalisation is the part that matters. Turnover varies enormously between
 * models — live p75 age runs from 28 days (Mitsubishi ASX) to 286 (Tesla Model 3) — so a
 * single global threshold is simultaneously far too tight for one and far too loose for the
 * other, flagging between 0% and 76% of a model's inventory depending on which model it is.
 * Re-ranking each listing inside its own model shifts its age percentile by 7.5 points on
 * average and moves 6.3% of listings in or out of the oldest tenth.
 *
 * <p>Splitting <em>below</em> that was tested and deliberately rejected. Against a placebo
 * that resplits the same model into the same number of equal groups at random, a price
 * quartile moved classifications 3.37 points (placebo 2.53) and flipped 2.88% of top-decile
 * calls (placebo 1.95%); generation moved 2.04 (placebo 1.65) and flipped 1.64% (placebo
 * 1.18%). Roughly three quarters of the apparent bucket effect is just smaller samples
 * jittering, bought by quartering the sample. Kilometres do not separate at all — median
 * days-to-sell is 47/46/46/48/44/42 across the &lt;50k…250k+ buckets. So this resolver takes
 * whatever slice the ladder already accepted and, when that slice is too thin, falls back to
 * the whole generation rather than inventing a finer partition.
 */
@Component
public class MarketAgingResolver {

    private final int minSampleSize;
    private final double slowPercentile;
    private final double stuckPercentile;

    public MarketAgingResolver(
            @Value("${analytics.aging.min-sample-size:12}") int minSampleSize,
            @Value("${analytics.aging.slow-percentile:0.75}") double slowPercentile,
            @Value("${analytics.aging.stuck-percentile:0.90}") double stuckPercentile) {
        this.minSampleSize = minSampleSize;
        this.slowPercentile = slowPercentile;
        this.stuckPercentile = stuckPercentile;
    }

    /**
     * @param resolution  the ladder's output; the accepted rung is used when it carries
     *                    enough live listings, otherwise the whole-generation rung. The data
     *                    above says that fallback costs essentially nothing — 97% of live
     *                    offers sit in a generation with 30+ of them — while a thin rung
     *                    would put the cuts entirely at the mercy of a handful of rows
     * @param daysListed  the car's own age; null when its listing date is unknown
     * @return never null; {@link MarketAging.Verdict#UNKNOWN} when no usable distribution exists
     */
    public MarketAging resolve(ComparableSliceResolver.Resolution resolution, Integer daysListed) {
        List<Integer> ages = ages(resolution.accepted());
        if (ages.size() < minSampleSize) {
            List<Integer> generationAges = ages(resolution.generation());
            if (generationAges.size() > ages.size()) {
                ages = generationAges;
            }
        }
        return resolve(ages, daysListed);
    }

    /**
     * Distribution-level entry point, for callers holding raw listing ages rather than a
     * resolved ladder. {@code ages} need not be sorted.
     */
    public MarketAging resolve(List<Integer> ages, Integer daysListed) {
        List<Integer> sorted = ages.stream()
                .filter(Objects::nonNull)
                .filter(age -> age >= 0)
                .sorted(Comparator.naturalOrder())
                .toList();

        if (sorted.size() < minSampleSize || daysListed == null) {
            return MarketAging.unknown(daysListed, sorted.size());
        }

        Integer median = percentile(sorted, 0.5);
        Integer slow = percentile(sorted, slowPercentile);
        Integer stuck = percentile(sorted, stuckPercentile);

        return new MarketAging(
                daysListed,
                agePercentile(sorted, daysListed),
                median,
                slow,
                stuck,
                sorted.size(),
                verdict(daysListed, median, slow, stuck));
    }

    /**
     * Cuts are compared with {@code >=}, not {@code >}: listing ages are whole days and pile
     * up on round numbers, so a strict comparison would silently spare every car sitting
     * exactly on its slice's threshold.
     */
    private static MarketAging.Verdict verdict(int daysListed, Integer median, Integer slow, Integer stuck) {
        if (stuck != null && daysListed >= stuck) return MarketAging.Verdict.STUCK;
        if (slow != null && daysListed >= slow)   return MarketAging.Verdict.SLOW;
        if (median != null && daysListed >= median) return MarketAging.Verdict.NORMAL;
        return MarketAging.Verdict.FRESH;
    }

    /**
     * Share of the slice this car is at least as old as. Counts listings at or below its own
     * age, so the car's own row (when it is in the slice) counts toward its percentile the
     * same way it does in the price percentile next door.
     */
    private static Integer agePercentile(List<Integer> sortedAges, int daysListed) {
        long atOrBelow = sortedAges.stream().filter(age -> age <= daysListed).count();
        return (int) Math.round(100.0 * atOrBelow / sortedAges.size());
    }

    private static Integer percentile(List<Integer> sortedAges, double percentile) {
        Double value = PercentileMath.interpolate(
                sortedAges.stream().map(Integer::doubleValue).toList(), percentile);
        return value != null ? (int) Math.round(value) : null;
    }

    private static List<Integer> ages(ComparableSlice slice) {
        if (slice == null) {
            return List.of();
        }
        return slice.active().stream().map(ActiveCarRaw::daysListed).filter(Objects::nonNull).toList();
    }
}
