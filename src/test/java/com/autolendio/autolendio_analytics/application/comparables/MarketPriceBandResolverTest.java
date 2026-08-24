package com.autolendio.autolendio_analytics.application.comparables;

import com.autolendio.autolendio_analytics.application.dto.comparables.MarketPriceBand;
import com.autolendio.autolendio_analytics.domain.model.analytics.Confidence;
import com.autolendio.autolendio_analytics.domain.model.analytics.ConfigStatsView;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class MarketPriceBandResolverTest {

    private final MarketPriceBandResolver resolver = new MarketPriceBandResolver(8, 8.0);

    private static ConfigStatsView stats(long sold, long active, String soldMedian, String askingMedian) {
        return new ConfigStatsView(
                sold, active, null, null, null, Confidence.AMBER,
                soldMedian != null ? new BigDecimal(soldMedian) : null,
                soldMedian != null ? new BigDecimal(soldMedian) : null,
                soldMedian != null ? new BigDecimal(soldMedian) : null,
                askingMedian != null ? new BigDecimal(askingMedian) : null,
                null,
                Confidence.AMBER, null, null);
    }

    private static ConfigStatsView statsWithGap(Integer askingGapPct) {
        return new ConfigStatsView(
                80, 40, null, null, null, Confidence.GREEN,
                new BigDecimal("12000"), new BigDecimal("12000"), new BigDecimal("12000"),
                new BigDecimal("13000"), askingGapPct, Confidence.GREEN, null, null);
    }

    private static List<BigDecimal> prices(String... values) {
        return Stream.of(values).map(BigDecimal::new).toList();
    }

    private static List<BigDecimal> repeat(String value, int count) {
        return Collections.nCopies(count, new BigDecimal(value));
    }

    @Test
    void solidConsistentSoldSampleYieldsSoldBand() {
        MarketPriceBand band = resolver.resolve(
                stats(8, 5, "12000", "13000"),
                repeat("12000", 8),
                repeat("13000", 5),
                statsWithGap(null));

        assertEquals(MarketPriceBand.Source.SOLD, band.source());
        assertEquals(0, new BigDecimal("12000").compareTo(band.mid()));
        assertFalse(band.lowCertainty());
    }

    @Test
    void thinSoldSampleIsPooledWithDiscountedAskingPrices() {
        // 2 sold at 10 000, 2 asking at 10 000 -> pool {10000, 10000, 9200, 9200}
        MarketPriceBand band = resolver.resolve(
                stats(2, 2, "10000", "10000"),
                repeat("10000", 2),
                repeat("10000", 2),
                statsWithGap(null));

        assertEquals(MarketPriceBand.Source.LISTING_ANCHORED, band.source());
        assertEquals(0, new BigDecimal("9600").compareTo(band.mid()));
        assertTrue(band.lowCertainty());
    }

    @Test
    void contaminatedSoldPricesAreExcludedFromTheAnchoredBand() {
        // "sold" median 25 000 above asking median 20 000 with enough actives -> fake sales dropped
        MarketPriceBand band = resolver.resolve(
                stats(6, 6, "25000", "20000"),
                repeat("25000", 6),
                repeat("20000", 6),
                statsWithGap(null));

        assertEquals(MarketPriceBand.Source.LISTING_ANCHORED, band.source());
        // 20 000 × 0.92 default discount — the 25k relist prices must not pull the band up
        assertEquals(0, new BigDecimal("18400").compareTo(band.mid()));
        assertEquals(0, new BigDecimal("18400").compareTo(band.high()));
    }

    @Test
    void largeSoldSampleContradictingAskingIsAlsoAnchored() {
        MarketPriceBand band = resolver.resolve(
                stats(10, 6, "25000", "20000"),
                repeat("25000", 10),
                repeat("20000", 6),
                statsWithGap(null));

        assertEquals(MarketPriceBand.Source.LISTING_ANCHORED, band.source());
    }

    @Test
    void fewAskingPricesCannotVetoASolidSoldBand() {
        // only 2 actives: their median is too noisy to overrule 8 recorded sales
        MarketPriceBand band = resolver.resolve(
                stats(8, 2, "25000", "20000"),
                repeat("25000", 8),
                repeat("20000", 2),
                statsWithGap(null));

        assertEquals(MarketPriceBand.Source.SOLD, band.source());
    }

    @Test
    void discountIsDerivedFromGenerationAskingGapWhenAvailable() {
        // gap 10% -> discount 10/110 ≈ 9.09% -> 20 000 × 0.9091 = 18 182
        MarketPriceBand band = resolver.resolve(
                stats(0, 4, null, "20000"),
                List.of(),
                repeat("20000", 4),
                statsWithGap(10));

        assertEquals(MarketPriceBand.Source.LISTING_ANCHORED, band.source());
        assertEquals(0, new BigDecimal("18182").compareTo(band.mid()));
    }

    @Test
    void discountFromGapIsClamped() {
        // gap 60% would mean a 37.5% discount; clamped to 15%
        MarketPriceBand band = resolver.resolve(
                stats(0, 4, null, "20000"),
                List.of(),
                repeat("20000", 4),
                statsWithGap(60));

        assertEquals(0, new BigDecimal("17000").compareTo(band.mid()));
    }

    @Test
    void thinSoldSampleWithoutActivesStillYieldsABandButFlaggedThin() {
        MarketPriceBand band = resolver.resolve(
                stats(5, 0, "12000", null),
                repeat("12000", 5),
                List.of(),
                statsWithGap(null));

        assertEquals(MarketPriceBand.Source.SOLD_THIN, band.source());
        assertEquals(0, new BigDecimal("12000").compareTo(band.mid()));
        assertTrue(band.lowCertainty());
    }

    @Test
    void percentilesInterpolateAcrossThePool() {
        MarketPriceBand band = resolver.resolve(
                stats(8, 0, "12000", null),
                prices("10000", "11000", "12000", "13000", "14000", "15000", "16000", "17000"),
                List.of(),
                statsWithGap(null));

        assertEquals(MarketPriceBand.Source.SOLD, band.source());
        assertEquals(0, new BigDecimal("11750").compareTo(band.low()));
        assertEquals(0, new BigDecimal("13500").compareTo(band.mid()));
        assertEquals(0, new BigDecimal("15250").compareTo(band.high()));
    }

    @Test
    void nullPricesAreIgnored() {
        List<BigDecimal> withNulls = new java.util.ArrayList<>(repeat("13000", 4));
        withNulls.add(null);

        MarketPriceBand band = resolver.resolve(
                stats(0, 5, null, "13000"),
                List.of(),
                withNulls,
                statsWithGap(null));

        assertEquals(MarketPriceBand.Source.LISTING_ANCHORED, band.source());
        assertEquals(0, new BigDecimal("11960").compareTo(band.mid()));   // 13 000 × 0.92
    }

    @Test
    void noPricesAnywhereYieldsNoBand() {
        assertNull(resolver.resolve(stats(0, 0, null, null), List.of(), List.of(), statsWithGap(null)));
    }
}
