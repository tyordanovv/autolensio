package com.autolendio.autolendio_analytics.application.service.analytics;

import com.autolendio.autolendio_analytics.application.dto.model.*;
import com.autolendio.autolendio_analytics.application.util.PercentileMath;
import com.autolendio.autolendio_analytics.domain.model.analytics.Confidence;
import com.autolendio.autolendio_analytics.domain.model.analytics.ConfigStatsView;
import com.autolendio.autolendio_analytics.domain.port.out.analytics.CarStatsCalculationPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Per-config derived analytics over the raw sold/active rows of one filter scope.
 * All medians/percentiles use PERCENTILE_CONT-style linear interpolation so Java-side
 * numbers match the SQL-side dashboard aggregates. Means are gone on purpose —
 * sell-time and price distributions are right-skewed and a mean overstates the typical
 * value; every stat is median + p25/p75, gated through {@link ConfigStatsFactory}.
 */
@Component
@RequiredArgsConstructor
public class SoldCarAnalyticsCalculator implements CarStatsCalculationPort {

    private final ConfigStatsFactory statsFactory;

    private record FuelGearboxKey(String engine, String gearbox) {}

    /**
     * Headline stats for the entire filtered scope: sold rows drive velocity and sold
     * prices, active rows contribute asking-price context only.
     */
    @Override
    public ConfigStatsView overallStats(List<SoldCarRaw> soldRows, List<ActiveCarRaw> activeRows) {
        return buildStats(consistentSold(soldRows), activeRows);
    }

    public List<FuelGearboxStatsView> fuelGearboxStats(List<SoldCarRaw> soldRows, List<ActiveCarRaw> activeRows) {
        Map<FuelGearboxKey, List<SoldCarRaw>> soldByKey = consistentSold(soldRows).stream()
                .collect(Collectors.groupingBy(r ->
                        new FuelGearboxKey(nullToUnknown(r.engine()), nullToUnknown(r.gearbox()))));
        Map<FuelGearboxKey, List<ActiveCarRaw>> activeByKey = activeRows.stream()
                .collect(Collectors.groupingBy(r ->
                        new FuelGearboxKey(nullToUnknown(r.engine()), nullToUnknown(r.gearbox()))));

        TreeSet<FuelGearboxKey> allKeys = new TreeSet<>(
                Comparator.comparing(FuelGearboxKey::engine).thenComparing(FuelGearboxKey::gearbox));
        allKeys.addAll(soldByKey.keySet());
        allKeys.addAll(activeByKey.keySet());

        return allKeys.stream()
                .map(key -> new FuelGearboxStatsView(
                        key.engine(),
                        key.gearbox(),
                        buildStats(
                                soldByKey.getOrDefault(key, List.of()),
                                activeByKey.getOrDefault(key, List.of()))))
                .sorted(Comparator.comparingLong((FuelGearboxStatsView v) ->
                        v.stats().soldCount() + v.stats().activeCount()).reversed())
                .toList();
    }

    public List<PriceVelocityView> velocityByPriceBucket(List<SoldCarRaw> soldRows) {
        return velocityBuckets(soldRows,
                r -> r.lastPrice() != null,
                r -> priceBucket(r.lastPrice()),
                (bucket, soldUnits, dtsMedian, confidence) ->
                        new PriceVelocityView(bucket, soldUnits, dtsMedian, confidence),
                PriceVelocityView::confidence,
                PriceVelocityView::dtsMedian);
    }

    public List<MileageVelocityView> velocityByMileage(List<SoldCarRaw> soldRows) {
        return velocityBuckets(soldRows,
                r -> r.km() != null,
                r -> mileageRange(r.km()),
                (bucket, soldUnits, dtsMedian, confidence) ->
                        new MileageVelocityView(bucket, soldUnits, dtsMedian, confidence),
                MileageVelocityView::confidence,
                MileageVelocityView::dtsMedian);
    }

    public List<SoldUnitsWeeklyView> soldUnitsWeeklyTrend(List<SoldCarRaw> soldRows) {
        return soldRows.stream()
                .filter(r -> r.soldDate() != null)
                .collect(Collectors.groupingBy(
                        r -> r.soldDate().with(DayOfWeek.MONDAY),
                        Collectors.counting()))
                .entrySet().stream()
                .map(e -> new SoldUnitsWeeklyView(e.getKey(), e.getValue()))
                .sorted(Comparator.comparing(SoldUnitsWeeklyView::weekStart))
                .toList();
    }

    /**
     * Bucket with the lowest dtsMedian among buckets at/above the velocity sample
     * threshold (non-RED). Null when no bucket qualifies — a 1-sale bucket must never
     * headline as "fastest".
     */
    public SweetSpotView priceSweetSpot(List<PriceVelocityView> buckets) {
        return sweetSpot(buckets, PriceVelocityView::dtsMedian,
                v -> new SweetSpotView(v.priceBucket(), v.dtsMedian(), v.soldUnits()),
                Comparator.comparingLong(PriceVelocityView::soldUnits).reversed());
    }

    public SweetSpotView mileageSweetSpot(List<MileageVelocityView> buckets) {
        return sweetSpot(buckets, MileageVelocityView::dtsMedian,
                v -> new SweetSpotView(v.mileageRange(), v.dtsMedian(), v.soldUnits()),
                Comparator.comparingLong(MileageVelocityView::soldUnits).reversed());
    }

    // ── shared internals ─────────────────────────────────────────────

    /**
     * Rows with a null listing or delist date cannot contribute a days-to-sell value;
     * dropping them up front keeps counts and day stats describing the same population.
     * (The repository already filters these — this keeps the calculator honest on its own.)
     */
    private static List<SoldCarRaw> consistentSold(List<SoldCarRaw> soldRows) {
        return soldRows.stream()
                .filter(r -> r.listingCreatedAt() != null && r.soldDate() != null)
                .toList();
    }

    private ConfigStatsView buildStats(List<SoldCarRaw> sold, List<ActiveCarRaw> active) {
        List<Long> days = sold.stream()
                .map(r -> ChronoUnit.DAYS.between(r.listingCreatedAt(), r.soldDate()))
                .sorted()
                .toList();
        List<BigDecimal> soldPrices = sold.stream()
                .map(SoldCarRaw::lastPrice)
                .filter(java.util.Objects::nonNull)
                .sorted()
                .toList();
        List<BigDecimal> askingPrices = active.stream()
                .map(ActiveCarRaw::lastPrice)
                .filter(java.util.Objects::nonNull)
                .sorted()
                .toList();
        // Ages of listings that are still up. Never mixed into `days` above: those cars sold,
        // these have not, and folding a censored observation into days-to-sell would quietly
        // inflate it. Kept separate so a surface can show both and say which is which.
        List<Integer> liveAges = active.stream()
                .map(ActiveCarRaw::daysListed)
                .filter(java.util.Objects::nonNull)
                .filter(age -> age >= 0)
                .toList();

        return statsFactory.build(
                sold.size(),
                active.size(),
                percentileDays(days, 0.5),
                percentileDays(days, 0.25),
                percentileDays(days, 0.75),
                PercentileMath.percentilePrice(soldPrices, 0.25),
                PercentileMath.percentilePrice(soldPrices, 0.5),
                PercentileMath.percentilePrice(soldPrices, 0.75),
                PercentileMath.percentilePrice(askingPrices, 0.5),
                staleSharePct(liveAges));
    }

    /**
     * Share of live listings that have been up past the stale window, rounded to a whole
     * percent. Null on an empty sample rather than 0 — "no listings" and "none of them are
     * stale" are opposite readings of the same screen.
     */
    private Integer staleSharePct(List<Integer> liveAges) {
        if (liveAges.isEmpty()) {
            return null;
        }
        long stale = liveAges.stream().filter(age -> age > statsFactory.staleAfterDays()).count();
        return (int) Math.round(100.0 * stale / liveAges.size());
    }

    private interface VelocityViewFactory<V> {
        V create(String bucket, long soldUnits, Integer dtsMedian, Confidence confidence);
    }

    private <V> List<V> velocityBuckets(List<SoldCarRaw> soldRows,
                                        java.util.function.Predicate<SoldCarRaw> hasBucketValue,
                                        Function<SoldCarRaw, String> bucketOf,
                                        VelocityViewFactory<V> viewFactory,
                                        Function<V, Confidence> confidenceOf,
                                        Function<V, Integer> dtsMedianOf) {
        return consistentSold(soldRows).stream()
                .filter(hasBucketValue)
                .collect(Collectors.groupingBy(bucketOf))
                .entrySet().stream()
                .map(e -> {
                    List<Long> days = e.getValue().stream()
                            .map(r -> ChronoUnit.DAYS.between(r.listingCreatedAt(), r.soldDate()))
                            .sorted()
                            .toList();
                    long soldUnits = e.getValue().size();
                    Confidence confidence = statsFactory.velocityConfidence(soldUnits);
                    Integer dtsMedian = confidence != Confidence.RED
                            ? percentileDays(days, 0.5)
                            : null;
                    return viewFactory.create(e.getKey(), soldUnits, dtsMedian, confidence);
                })
                // confidence first: a 1-sale bucket must never rank above a 20-sale bucket
                .sorted(Comparator.comparing(confidenceOf, Comparator.reverseOrder())
                        .thenComparing(dtsMedianOf, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    private <V> SweetSpotView sweetSpot(List<V> buckets,
                                        Function<V, Integer> dtsMedianOf,
                                        Function<V, SweetSpotView> toSweetSpot,
                                        Comparator<V> tieBreaker) {
        return buckets.stream()
                // non-RED buckets are exactly those at/above the sample threshold,
                // and only they carry a published dtsMedian
                .filter(v -> dtsMedianOf.apply(v) != null)
                .min(Comparator.comparing(dtsMedianOf).thenComparing(tieBreaker))
                .map(toSweetSpot)
                .orElse(null);
    }

    /** PERCENTILE_CONT-style linear interpolation over sorted day counts, rounded to whole days. */
    private static Integer percentileDays(List<Long> sortedValues, double percentile) {
        Double value = PercentileMath.interpolate(sortedValues.stream().map(Long::doubleValue).toList(), percentile);
        return value != null ? (int) Math.round(value) : null;
    }

    private static String nullToUnknown(String value) {
        return value != null ? value : "unknown";
    }

    // bucket boundaries are unchanged from the pre-refactor implementation

    private static String priceBucket(BigDecimal price) {
        double p = price.doubleValue();
        if (p < 2000)  return "0-2k";
        if (p < 3000)  return "2-3k";
        if (p < 4000)  return "3-4k";
        if (p < 5000)  return "4-5k";
        if (p < 6000)  return "5-6k";
        if (p < 7000)  return "6-7k";
        if (p < 8000)  return "7-8k";
        if (p < 9000)  return "8-9k";
        if (p < 10000) return "9-10k";
        if (p < 12000) return "10-12k";
        if (p < 14000) return "12-14k";
        if (p < 16000) return "14-16k";
        if (p < 18000) return "16-18k";
        if (p < 20000) return "18-20k";
        if (p < 25000) return "20-25k";
        if (p < 30000) return "25-30k";
        if (p < 35000) return "30-35k";
        if (p < 40000) return "35-40k";
        if (p < 45000) return "40-45k";
        if (p < 50000) return "45-50k";
        return "50k+";
    }

    private static String mileageRange(int km) {
        if (km < 10000)  return "0-10k";
        if (km < 20000)  return "10-20k";
        if (km < 30000)  return "20-30k";
        if (km < 40000)  return "30-40k";
        if (km < 50000)  return "40-50k";
        if (km < 60000)  return "50-60k";
        if (km < 70000)  return "60-70k";
        if (km < 80000)  return "70-80k";
        if (km < 90000)  return "80-90k";
        if (km < 100000) return "90-100k";
        if (km < 120000) return "100-120k";
        if (km < 140000) return "120-140k";
        if (km < 160000) return "140-160k";
        if (km < 180000) return "160-180k";
        if (km < 200000) return "180-200k";
        if (km < 250000) return "200-250k";
        return "250k+";
    }
}
