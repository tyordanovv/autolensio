package com.autolendio.autolendio_analytics.application.comparables;

import com.autolendio.autolendio_analytics.application.dto.comparables.MarketAging;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarketAgingResolverTest {

    private final MarketAgingResolver resolver = new MarketAgingResolver(12, 0.75, 0.90);

    private static List<Integer> agesFrom(int firstAge, int lastAge) {
        return IntStream.rangeClosed(firstAge, lastAge).boxed().toList();
    }

    @Test
    void placesACarInTheDistributionOfLiveListingAges() {
        List<Integer> ages = agesFrom(1, 20);   // median 11, p75 15, p90 18

        assertEquals(MarketAging.Verdict.FRESH, resolver.resolve(ages, 5).verdict());
        assertEquals(MarketAging.Verdict.NORMAL, resolver.resolve(ages, 12).verdict());
        assertEquals(MarketAging.Verdict.SLOW, resolver.resolve(ages, 16).verdict());
        assertEquals(MarketAging.Verdict.STUCK, resolver.resolve(ages, 19).verdict());
    }

    @Test
    void reportsTheCutsItUsedSoASurfaceCanExplainTheVerdict() {
        MarketAging aging = resolver.resolve(agesFrom(1, 20), 19);

        assertEquals(19, aging.daysListed());
        assertEquals(11, aging.medianDaysListed());
        assertEquals(15, aging.slowDaysListed());
        assertEquals(18, aging.stuckDaysListed());
        assertEquals(20, aging.sampleSize());
        assertEquals(95, aging.agePercentile());
    }

    /**
     * The whole reason the live pool is used rather than a fixed day count: the same age means
     * opposite things in a fast-turning model and a slow one. These two distributions are drawn
     * to match the extremes in production — Mitsubishi ASX sits at a p75 of 28 days, Tesla
     * Model 3 at 286 — where any single global threshold is simultaneously far too tight for
     * one and far too loose for the other.
     */
    @Test
    void theSameAgeIsSlowInAFastModelAndFineInASlowOne() {
        List<Integer> fastTurning = agesFrom(1, 40);
        List<Integer> slowTurning = agesFrom(1, 400);

        assertEquals(MarketAging.Verdict.STUCK, resolver.resolve(fastTurning, 60).verdict());
        assertEquals(MarketAging.Verdict.FRESH, resolver.resolve(slowTurning, 60).verdict());
    }

    /**
     * Percentile cuts are self-calibrating by construction, which is the property a fixed
     * threshold lacks: on production data a flat 90-day cut flagged between 0% and 76% of a
     * model's live inventory depending on the model. Whatever the shape of the distribution,
     * the slow cut must flag about a quarter of it and the stuck cut about a tenth.
     */
    @Test
    void flagRatesStayCalibratedWhateverTheShapeOfTheDistribution() {
        Random random = new Random(42);
        List<List<Integer>> shapes = List.of(
                agesFrom(1, 200),                                                           // uniform
                IntStream.range(0, 200).map(i -> i * i / 40).boxed().toList(),              // long right tail
                IntStream.range(0, 200).map(i -> 200 - (200 - i) * (200 - i) / 200).boxed().toList(), // left tail
                IntStream.range(0, 200).map(i -> 30 + random.nextInt(20)).boxed().toList());// tight cluster

        for (List<Integer> ages : shapes) {
            long slowOrWorse = ages.stream().filter(age -> resolver.resolve(ages, age).longStayer()).count();
            long stuck = ages.stream()
                    .filter(age -> resolver.resolve(ages, age).verdict() == MarketAging.Verdict.STUCK)
                    .count();

            assertTrue(Math.abs(100.0 * slowOrWorse / ages.size() - 25) <= 10,
                    "slow-or-worse rate off for " + ages.subList(0, 5) + "...");
            assertTrue(Math.abs(100.0 * stuck / ages.size() - 10) <= 10,
                    "stuck rate off for " + ages.subList(0, 5) + "...");
        }
    }

    /**
     * The one shape the calibration above cannot hold for. When a large block of listings share
     * one age and a cut lands on it, every car at that age is flagged — a quarter of this slice
     * rather than the nominal tenth. That is the correct call, not a miss: those cars really are
     * the oldest of their slice and nothing in the data distinguishes them from one another. Worth
     * pinning because it fixes the direction of the error — ties over-flag, never under-flag, so
     * the signal stays conservative.
     */
    @Test
    void tiesOnACutFlagEveryCarSharingThatAgeRatherThanAnArbitrarySubset() {
        List<Integer> bimodal = IntStream.range(0, 200).map(i -> i < 150 ? 10 : 300).boxed().toList();

        assertEquals(300, resolver.resolve(bimodal, 300).stuckDaysListed());
        assertEquals(MarketAging.Verdict.STUCK, resolver.resolve(bimodal, 300).verdict());
        // the median is 10 as well, so the other 150 land on it rather than below it
        assertEquals(MarketAging.Verdict.NORMAL, resolver.resolve(bimodal, 10).verdict());

        long stuck = bimodal.stream()
                .filter(age -> resolver.resolve(bimodal, age).verdict() == MarketAging.Verdict.STUCK)
                .count();
        assertEquals(50, stuck);
    }

    @Test
    void aThinSampleIsReportedAsUnknownRatherThanRankedOffAHandfulOfRows() {
        MarketAging aging = resolver.resolve(agesFrom(1, 11), 300);

        assertEquals(MarketAging.Verdict.UNKNOWN, aging.verdict());
        assertEquals(11, aging.sampleSize());
        assertEquals(300, aging.daysListed());
        assertNull(aging.agePercentile());
        assertNull(aging.slowDaysListed());
        assertFalse(aging.longStayer());
    }

    @Test
    void anUnknownOwnAgeYieldsUnknownEvenWithAHealthySample() {
        assertEquals(MarketAging.Verdict.UNKNOWN, resolver.resolve(agesFrom(1, 200), null).verdict());
    }

    @Test
    void nullAndNegativeAgesAreDroppedBeforeRanking() {
        List<Integer> ages = new ArrayList<>(agesFrom(1, 20));
        ages.addAll(Arrays.asList(null, null, -3));

        MarketAging aging = resolver.resolve(ages, 19);

        assertEquals(20, aging.sampleSize());
        assertEquals(15, aging.slowDaysListed());
    }

    @Test
    void inputOrderDoesNotChangeTheAnswer() {
        List<Integer> shuffled = new ArrayList<>(agesFrom(1, 200));
        Collections.shuffle(shuffled, new Random(7));

        assertEquals(resolver.resolve(agesFrom(1, 200), 150), resolver.resolve(shuffled, 150));
    }

    /**
     * Listing ages are whole days and pile up on round numbers, so the cuts compare with
     * {@code >=}: a car sitting exactly on its slice's threshold must not be spared.
     */
    @Test
    void aCarSittingExactlyOnACutIsCountedAgainstIt() {
        List<Integer> ages = agesFrom(1, 20);

        assertEquals(MarketAging.Verdict.SLOW, resolver.resolve(ages, 15).verdict());
        assertEquals(MarketAging.Verdict.STUCK, resolver.resolve(ages, 18).verdict());
        assertEquals(MarketAging.Verdict.NORMAL, resolver.resolve(ages, 11).verdict());
    }
}
