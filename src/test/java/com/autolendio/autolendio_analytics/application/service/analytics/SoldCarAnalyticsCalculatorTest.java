package com.autolendio.autolendio_analytics.application.service.analytics;

import com.autolendio.autolendio_analytics.application.dto.model.*;
import com.autolendio.autolendio_analytics.domain.model.analytics.Confidence;
import com.autolendio.autolendio_analytics.domain.model.analytics.ConfigStatsView;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SoldCarAnalyticsCalculatorTest {

    private final SoldCarAnalyticsCalculator calculator =
            new SoldCarAnalyticsCalculator(new ConfigStatsFactory(5, 15, 5, 15, 12, 90));

    private static final LocalDate SOLD = LocalDate.of(2024, 6, 3); // a Monday

    private SoldCarRaw sold(String engine, String gearbox, Integer km, BigDecimal price, int daysToSell) {
        return new SoldCarRaw(engine, gearbox, km, price, SOLD.minusDays(daysToSell), SOLD);
    }

    private SoldCarRaw soldOnDay(LocalDate soldDate, int daysToSell) {
        return new SoldCarRaw("Diesel", "Manual", 80000, new BigDecimal("10000"),
                soldDate.minusDays(daysToSell), soldDate);
    }

    private ActiveCarRaw active(String engine, String gearbox, BigDecimal price) {
        return new ActiveCarRaw(engine, gearbox, 80000, price, 30);
    }

    /** n sold diesel/manual rows with the given days-to-sell values, price 10000. */
    private List<SoldCarRaw> soldWithDays(int... days) {
        List<SoldCarRaw> rows = new ArrayList<>();
        for (int d : days) {
            rows.add(sold("Diesel", "Manual", 80000, new BigDecimal("10000"), d));
        }
        return rows;
    }

    // ── median over right-skewed data ────────────────────────────────

    @Test
    void overallStats_reportsMedianNotMeanOnRightSkewedSample() {
        // days: 5,6,7,8,9,10,11,12,13,120 → mean 20.1, median 9.5 → 10
        var rows = soldWithDays(5, 6, 7, 8, 9, 10, 11, 12, 13, 120);

        ConfigStatsView stats = calculator.overallStats(rows, List.of());

        assertEquals(10, stats.dtsMedian());   // ~median; nowhere near the mean of 20
        assertTrue(stats.dtsMedian() < 15, "median must not be dragged up by the outlier");
        assertEquals(7, stats.dtsP25());
        assertEquals(12, stats.dtsP75());
    }

    @Test
    void overallStats_priceUsesPercentilesNotMean() {
        // prices: 9 × 10000 + 1 × 100000 → mean 19000, median 10000
        var rows = new ArrayList<>(soldWithDays(10, 10, 10, 10, 10, 10, 10, 10, 10));
        rows.add(sold("Diesel", "Manual", 80000, new BigDecimal("100000"), 10));

        ConfigStatsView stats = calculator.overallStats(rows, List.of());

        assertEquals(new BigDecimal("10000"), stats.priceMedian());
    }

    // ── RED gating ───────────────────────────────────────────────────

    @Test
    void overallStats_redGatesDtsOnThreeRowGroup() {
        ConfigStatsView stats = calculator.overallStats(soldWithDays(5, 10, 15), List.of());

        assertEquals(3, stats.soldCount());
        assertEquals(Confidence.RED, stats.dtsConfidence());
        assertNull(stats.dtsMedian());
        assertNull(stats.dtsP25());
        assertNull(stats.dtsP75());
    }

    @Test
    void overallStats_emptyGroupIsRedWithNulls() {
        ConfigStatsView stats = calculator.overallStats(List.of(), List.of());

        assertEquals(0, stats.soldCount());
        assertEquals(0, stats.activeCount());
        assertEquals(Confidence.RED, stats.dtsConfidence());
        assertEquals(Confidence.RED, stats.priceConfidence());
        assertNull(stats.dtsMedian());
        assertNull(stats.priceMedian());
        assertNull(stats.askingMedian());
    }

    // ── null listingCreatedAt exclusion consistency ──────────────────

    @Test
    void overallStats_rowsWithNullListingDateAreExcludedFromCountsAndDays() {
        var rows = new ArrayList<>(soldWithDays(10, 10, 10, 10, 10, 10));
        rows.add(new SoldCarRaw("Diesel", "Manual", 80000, new BigDecimal("10000"), null, SOLD));

        ConfigStatsView stats = calculator.overallStats(rows, List.of());

        // the null-date row must not inflate soldCount while being absent from day stats
        assertEquals(6, stats.soldCount());
        assertEquals(10, stats.dtsMedian());
    }

    // ── asking gap wiring ────────────────────────────────────────────

    @Test
    void overallStats_computesAskingGapFromActiveMedian() {
        var soldRows = soldWithDays(10, 10, 10, 10, 10, 10);          // sold median 10000
        var activeRows = List.of(
                active("Diesel", "Manual", new BigDecimal("11000")),
                active("Diesel", "Manual", new BigDecimal("11000")),
                active("Diesel", "Manual", new BigDecimal("11000")));  // asking median 11000

        ConfigStatsView stats = calculator.overallStats(soldRows, activeRows);

        assertEquals(new BigDecimal("11000"), stats.askingMedian());
        assertEquals(10, stats.askingGapPct());
    }

    @Test
    void overallStats_gapIsNullWithoutActives() {
        ConfigStatsView stats = calculator.overallStats(soldWithDays(10, 10, 10, 10, 10, 10), List.of());
        assertNull(stats.askingGapPct());
    }

    @Test
    void overallStats_gapIsNullWithoutSolds() {
        var activeRows = List.of(
                active("Diesel", "Manual", new BigDecimal("11000")),
                active("Diesel", "Manual", new BigDecimal("11000")),
                active("Diesel", "Manual", new BigDecimal("11000")),
                active("Diesel", "Manual", new BigDecimal("11000")),
                active("Diesel", "Manual", new BigDecimal("11000")));

        ConfigStatsView stats = calculator.overallStats(List.of(), activeRows);

        assertEquals(new BigDecimal("11000"), stats.askingMedian());
        assertNull(stats.askingGapPct());
    }

    // ── fuelGearboxStats ─────────────────────────────────────────────

    @Test
    void fuelGearboxStats_matchesSoldAndActiveByGroupAndSortsByTotalCount() {
        var soldRows = List.of(
                sold("Diesel", "Manual", 80000, new BigDecimal("15000"), 20),
                sold("Diesel", "Manual", 90000, new BigDecimal("17000"), 10),
                sold("Petrol", "Auto",   50000, new BigDecimal("25000"), 30));
        var activeRows = List.of(
                active("Diesel", "Manual", new BigDecimal("18000")),
                active("Electric", "Auto", new BigDecimal("30000")));

        List<FuelGearboxStatsView> result = calculator.fuelGearboxStats(soldRows, activeRows);

        assertEquals(3, result.size());
        FuelGearboxStatsView diesel = result.getFirst();
        assertEquals("Diesel", diesel.fuelType());
        assertEquals("Manual", diesel.gearbox());
        assertEquals(2, diesel.stats().soldCount());
        assertEquals(1, diesel.stats().activeCount());
        assertEquals(new BigDecimal("18000"), diesel.stats().askingMedian());

        // active-only group still appears (price context) with zero solds
        FuelGearboxStatsView electric = result.stream()
                .filter(v -> v.fuelType().equals("Electric")).findFirst().orElseThrow();
        assertEquals(0, electric.stats().soldCount());
        assertEquals(1, electric.stats().activeCount());
        assertEquals(Confidence.RED, electric.stats().dtsConfidence());
    }

    @Test
    void fuelGearboxStats_nullEngineAndGearboxBecomeUnknown() {
        var soldRows = List.of(sold(null, null, 80000, new BigDecimal("15000"), 20));

        List<FuelGearboxStatsView> result = calculator.fuelGearboxStats(soldRows, List.of());

        assertEquals("unknown", result.getFirst().fuelType());
        assertEquals("unknown", result.getFirst().gearbox());
    }

    // ── velocity buckets ─────────────────────────────────────────────

    @Test
    void velocityByPriceBucket_redBucketHasNullMedianButKeepsCount() {
        // 3 sales in 8-9k → below threshold 5 → RED, null median
        var rows = List.of(
                sold("Diesel", "Manual", 80000, new BigDecimal("8500"), 5),
                sold("Diesel", "Manual", 80000, new BigDecimal("8600"), 6),
                sold("Diesel", "Manual", 80000, new BigDecimal("8700"), 7));

        List<PriceVelocityView> result = calculator.velocityByPriceBucket(rows);

        assertEquals(1, result.size());
        PriceVelocityView bucket = result.getFirst();
        assertEquals("8-9k", bucket.priceBucket());
        assertEquals(3, bucket.soldUnits());
        assertEquals(Confidence.RED, bucket.confidence());
        assertNull(bucket.dtsMedian());
    }

    @Test
    void velocityByPriceBucket_oneSaleBucketNeverRanksAboveThickBucket() {
        var rows = new ArrayList<SoldCarRaw>();
        // 20 sales in 10-12k, median 30 days → GREEN but slower
        for (int i = 0; i < 20; i++) {
            rows.add(sold("Diesel", "Manual", 80000, new BigDecimal("11000"), 30));
        }
        // 1 lightning-fast sale in 8-9k → RED
        rows.add(sold("Diesel", "Manual", 80000, new BigDecimal("8500"), 2));

        List<PriceVelocityView> result = calculator.velocityByPriceBucket(rows);

        assertEquals("10-12k", result.getFirst().priceBucket());
        assertEquals(Confidence.GREEN, result.getFirst().confidence());
        assertEquals("8-9k", result.getLast().priceBucket());
        assertEquals(Confidence.RED, result.getLast().confidence());
    }

    @Test
    void velocityByMileage_sortsByConfidenceThenMedian() {
        var rows = new ArrayList<SoldCarRaw>();
        for (int i = 0; i < 6; i++) {
            rows.add(sold("Diesel", "Manual", 95000, new BigDecimal("10000"), 40)); // AMBER, slow
        }
        for (int i = 0; i < 16; i++) {
            rows.add(sold("Diesel", "Manual", 45000, new BigDecimal("10000"), 35)); // GREEN, slower than amber
        }

        List<MileageVelocityView> result = calculator.velocityByMileage(rows);

        // GREEN outranks AMBER even with a higher median
        assertEquals("40-50k", result.getFirst().mileageRange());
        assertEquals(Confidence.GREEN, result.getFirst().confidence());
        assertEquals(35, result.getFirst().dtsMedian());
        assertEquals("90-100k", result.getLast().mileageRange());
        assertEquals(Confidence.AMBER, result.getLast().confidence());
    }

    // ── sweet spot ───────────────────────────────────────────────────

    @Test
    void priceSweetSpot_picksLowestMedianAmongQualifyingBuckets() {
        var rows = new ArrayList<SoldCarRaw>();
        for (int i = 0; i < 6; i++) {
            rows.add(sold("Diesel", "Manual", 80000, new BigDecimal("8500"), 12)); // 8-9k, median 12
        }
        for (int i = 0; i < 8; i++) {
            rows.add(sold("Diesel", "Manual", 80000, new BigDecimal("11000"), 25)); // 10-12k, median 25
        }

        SweetSpotView sweetSpot = calculator.priceSweetSpot(calculator.velocityByPriceBucket(rows));

        assertNotNull(sweetSpot);
        assertEquals("8-9k", sweetSpot.bucket());
        assertEquals(12, sweetSpot.dtsMedian());
        assertEquals(6, sweetSpot.soldUnits());
    }

    @Test
    void priceSweetSpot_neverSelectsBucketUnderSampleThreshold() {
        var rows = new ArrayList<SoldCarRaw>();
        // fastest bucket has only 2 sales → must be ignored
        rows.add(sold("Diesel", "Manual", 80000, new BigDecimal("5500"), 1));
        rows.add(sold("Diesel", "Manual", 80000, new BigDecimal("5500"), 2));
        for (int i = 0; i < 6; i++) {
            rows.add(sold("Diesel", "Manual", 80000, new BigDecimal("8500"), 20));
        }

        SweetSpotView sweetSpot = calculator.priceSweetSpot(calculator.velocityByPriceBucket(rows));

        assertNotNull(sweetSpot);
        assertEquals("8-9k", sweetSpot.bucket());
    }

    @Test
    void priceSweetSpot_isNullWhenNoBucketQualifies() {
        var rows = List.of(
                sold("Diesel", "Manual", 80000, new BigDecimal("8500"), 5),
                sold("Diesel", "Manual", 80000, new BigDecimal("11000"), 6));

        assertNull(calculator.priceSweetSpot(calculator.velocityByPriceBucket(rows)));
    }

    @Test
    void mileageSweetSpot_worksOverMileageBuckets() {
        var rows = new ArrayList<SoldCarRaw>();
        for (int i = 0; i < 6; i++) {
            rows.add(sold("Diesel", "Manual", 95000, new BigDecimal("10000"), 15));
        }

        SweetSpotView sweetSpot = calculator.mileageSweetSpot(calculator.velocityByMileage(rows));

        assertNotNull(sweetSpot);
        assertEquals("90-100k", sweetSpot.bucket());
        assertEquals(15, sweetSpot.dtsMedian());
    }

    // ── weekly trend ─────────────────────────────────────────────────

    @Test
    void soldUnitsWeeklyTrend_groupsByIsoWeekStart() {
        LocalDate monday = LocalDate.of(2024, 6, 3);
        var rows = List.of(
                soldOnDay(monday, 10),               // week of Jun 3
                soldOnDay(monday.plusDays(2), 10),   // same week (Wednesday)
                soldOnDay(monday.plusDays(6), 10),   // same week (Sunday)
                soldOnDay(monday.plusDays(7), 10));  // next week (Monday)

        List<SoldUnitsWeeklyView> trend = calculator.soldUnitsWeeklyTrend(rows);

        assertEquals(2, trend.size());
        assertEquals(monday, trend.get(0).weekStart());
        assertEquals(3, trend.get(0).soldUnits());
        assertEquals(monday.plusWeeks(1), trend.get(1).weekStart());
        assertEquals(1, trend.get(1).soldUnits());
    }

    // ── stale share ──────────────────────────────────────────────────

    private ActiveCarRaw activeAged(int daysListed) {
        return new ActiveCarRaw("Diesel", "Manual", 80000, new BigDecimal("10000"), daysListed);
    }

    private List<ActiveCarRaw> activesAged(int firstAge, int lastAge) {
        List<ActiveCarRaw> rows = new ArrayList<>();
        for (int age = firstAge; age <= lastAge; age++) {
            rows.add(activeAged(age));
        }
        return rows;
    }

    @Test
    void overallStats_reportsShareOfLiveListingsPastTheStaleWindow() {
        // ages 1..100, so 10 of them (91..100) are past the 90-day window
        ConfigStatsView stats = calculator.overallStats(soldWithDays(10, 12, 14, 16, 18, 20), activesAged(1, 100));

        assertEquals(10, stats.staleSharePct());
        assertEquals(90, stats.staleAfterDays());
    }

    @Test
    void overallStats_staleShareIsZeroWhenEverythingIsFresh() {
        ConfigStatsView stats = calculator.overallStats(soldWithDays(10, 12, 14, 16, 18, 20), activesAged(1, 30));

        assertEquals(0, stats.staleSharePct());
    }

    /**
     * Null rather than 0 on an empty sample: "nothing is for sale" and "nothing has gone
     * stale" would otherwise render as the same reassuring zero.
     */
    @Test
    void overallStats_staleShareIsNullWithNoLiveListings() {
        assertNull(calculator.overallStats(soldWithDays(10, 12, 14, 16, 18, 20), List.of()).staleSharePct());
    }

    /**
     * The two distributions must never be pooled. These live listings have all sat far longer
     * than anything in the sold sample, and days-to-sell has to stay exactly where it was —
     * folding a car that has not sold into it would quietly inflate the number every surface
     * quotes as "how long this takes to sell".
     */
    @Test
    void liveAgesNeverLeakIntoDaysToSell() {
        List<SoldCarRaw> sold = soldWithDays(10, 10, 10, 10, 10, 10);

        ConfigStatsView withoutActives = calculator.overallStats(sold, List.of());
        ConfigStatsView withOldActives = calculator.overallStats(sold, activesAged(300, 320));

        assertEquals(10, withoutActives.dtsMedian());
        assertEquals(10, withOldActives.dtsMedian());
        assertEquals(10, withOldActives.dtsP75());
        assertEquals(100, withOldActives.staleSharePct());
    }

    @Test
    void nullAndNegativeListingAgesAreSkipped() {
        List<ActiveCarRaw> actives = new ArrayList<>(activesAged(1, 100));
        actives.add(new ActiveCarRaw("Diesel", "Manual", 80000, new BigDecimal("10000"), null));
        actives.add(activeAged(-4));

        ConfigStatsView stats = calculator.overallStats(soldWithDays(10, 12, 14, 16, 18, 20), actives);

        assertEquals(10, stats.staleSharePct());   // unchanged by the two unusable rows
        assertEquals(102, stats.activeCount());    // counts stay whole, only the ages are filtered
    }
}
