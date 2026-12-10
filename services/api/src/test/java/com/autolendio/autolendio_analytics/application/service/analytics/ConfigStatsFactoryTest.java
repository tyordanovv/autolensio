package com.autolendio.autolendio_analytics.application.service.analytics;

import com.autolendio.autolendio_analytics.domain.model.analytics.Confidence;
import com.autolendio.autolendio_analytics.domain.model.analytics.ConfigStatsView;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class ConfigStatsFactoryTest {

    // defaults: velocity RED < 5, GREEN > 15; price RED (sold+active) < 5, GREEN > 15
    private final ConfigStatsFactory factory = new ConfigStatsFactory(5, 15, 5, 15, 12, 90);

    private ConfigStatsView build(long soldCount, long activeCount) {
        return factory.build(soldCount, activeCount,
                20, 10, 35,
                new BigDecimal("8000"), new BigDecimal("9000"), new BigDecimal("11000"),
                new BigDecimal("9900"), 40);
    }

    // ── RED ⇒ null gating ────────────────────────────────────────────

    @Test
    void redVelocityNullsAllDtsFieldsButKeepsCounts() {
        ConfigStatsView stats = build(3, 20);

        assertEquals(Confidence.RED, stats.dtsConfidence());
        assertNull(stats.dtsMedian());
        assertNull(stats.dtsP25());
        assertNull(stats.dtsP75());
        assertEquals(3, stats.soldCount());
        assertEquals(20, stats.activeCount());
    }

    @Test
    void amberVelocityPublishesDtsFields() {
        ConfigStatsView stats = build(10, 0);

        assertEquals(Confidence.AMBER, stats.dtsConfidence());
        assertEquals(20, stats.dtsMedian());
        assertEquals(10, stats.dtsP25());
        assertEquals(35, stats.dtsP75());
    }

    @Test
    void greenVelocityPublishesDtsFields() {
        ConfigStatsView stats = build(16, 0);

        assertEquals(Confidence.GREEN, stats.dtsConfidence());
        assertEquals(20, stats.dtsMedian());
    }

    @Test
    void velocityBoundariesAreRedAtFourAmberAtFiveAndFifteenGreenAtSixteen() {
        assertEquals(Confidence.RED, factory.velocityConfidence(4));
        assertEquals(Confidence.AMBER, factory.velocityConfidence(5));
        assertEquals(Confidence.AMBER, factory.velocityConfidence(15));
        assertEquals(Confidence.GREEN, factory.velocityConfidence(16));
    }

    // ── price confidence is independent of velocity ──────────────────

    @Test
    void priceStatsPublishEvenWhenVelocityIsRed() {
        // 3 solds (RED velocity) + 17 actives = 20 → GREEN price
        ConfigStatsView stats = build(3, 17);

        assertEquals(Confidence.RED, stats.dtsConfidence());
        assertEquals(Confidence.GREEN, stats.priceConfidence());
        assertEquals(new BigDecimal("9000"), stats.priceMedian());
        assertEquals(new BigDecimal("8000"), stats.priceP25());
        assertEquals(new BigDecimal("11000"), stats.priceP75());
        assertEquals(new BigDecimal("9900"), stats.askingMedian());
    }

    @Test
    void priceConfidenceCountsSoldPlusActive() {
        assertEquals(Confidence.RED, factory.priceConfidence(2, 2));
        assertEquals(Confidence.AMBER, factory.priceConfidence(2, 3));
        assertEquals(Confidence.GREEN, factory.priceConfidence(10, 6));
    }

    // ── askingGapPct ─────────────────────────────────────────────────

    @Test
    void askingGapIsRoundedPercentDifference() {
        // asking 9900 vs sold 9000 → +10%
        ConfigStatsView stats = build(10, 10);
        assertEquals(10, stats.askingGapPct());
    }

    @Test
    void askingGapCanBeNegative() {
        ConfigStatsView stats = factory.build(10, 10,
                20, 10, 35,
                new BigDecimal("8000"), new BigDecimal("10000"), new BigDecimal("11000"),
                new BigDecimal("9500"), 40);
        assertEquals(-5, stats.askingGapPct());
    }

    @Test
    void askingGapIsNullWhenAskingMedianMissing() {
        ConfigStatsView stats = factory.build(10, 10,
                20, 10, 35,
                new BigDecimal("8000"), new BigDecimal("9000"), new BigDecimal("11000"),
                null, 40);
        assertNull(stats.askingGapPct());
    }

    @Test
    void askingGapIsNullWhenSoldMedianMissing() {
        ConfigStatsView stats = factory.build(10, 10,
                20, 10, 35,
                null, null, null,
                new BigDecimal("9900"), 40);
        assertNull(stats.askingGapPct());
    }

    @Test
    void askingGapIsNullWhenPriceConfidenceIsRed() {
        // 1 sold + 2 active = 3 → price RED, even though both medians exist
        ConfigStatsView stats = build(1, 2);
        assertEquals(Confidence.RED, stats.priceConfidence());
        assertNull(stats.askingGapPct());
    }

    // ── degenerate inputs ────────────────────────────────────────────

    @Test
    void emptyGroupIsAllRedWithNullStats() {
        ConfigStatsView stats = factory.build(0, 0,
                null, null, null, null, null, null, null, null);

        assertEquals(0, stats.soldCount());
        assertEquals(Confidence.RED, stats.dtsConfidence());
        assertEquals(Confidence.RED, stats.priceConfidence());
        assertNull(stats.dtsMedian());
        assertNull(stats.priceMedian());
        assertNull(stats.askingGapPct());
    }

    @Test
    void zeroSoldMedianDoesNotDivideByZero() {
        ConfigStatsView stats = factory.build(10, 10,
                20, 10, 35,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                new BigDecimal("9900"), 40);
        assertNull(stats.askingGapPct());
    }

    // ── stale share ──────────────────────────────────────────────────

    @Test
    void staleShareIsPublishedOnceThereAreEnoughActiveListings() {
        ConfigStatsView stats = build(20, 12);   // min-sample-size is 12

        assertEquals(40, stats.staleSharePct());
        assertEquals(90, stats.staleAfterDays());
    }

    @Test
    void staleShareIsNulledBelowTheActiveSampleFloor() {
        ConfigStatsView stats = build(20, 11);

        assertNull(stats.staleSharePct());
        assertEquals(11, stats.activeCount());   // the count itself still stands
    }

    /**
     * Gated on actives alone, not on velocity confidence — that one is driven by soldCount,
     * while how long current listings have sat is measured entirely on the active side. A
     * slice nobody has sold a car in can still report a trustworthy stale share.
     */
    @Test
    void staleShareSurvivesRedVelocityConfidence() {
        ConfigStatsView stats = build(0, 20);

        assertEquals(Confidence.RED, stats.dtsConfidence());
        assertNull(stats.dtsMedian());
        assertEquals(40, stats.staleSharePct());
    }

    /** The threshold travels with the number so a caller can label it without guessing. */
    @Test
    void staleWindowIsReportedEvenWhenTheShareIsWithheld() {
        assertEquals(90, build(20, 2).staleAfterDays());
    }
}
