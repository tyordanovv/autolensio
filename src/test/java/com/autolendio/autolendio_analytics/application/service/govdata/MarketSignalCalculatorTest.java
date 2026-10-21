package com.autolendio.autolendio_analytics.application.service.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.ModelLiquidity;
import com.autolendio.autolendio_analytics.application.dto.govdata.ModelSignalView;
import com.autolendio.autolendio_analytics.application.service.govdata.MarketSignalCalculator.Evaluation;
import com.autolendio.autolendio_analytics.application.service.govdata.MarketSignalCalculator.Inputs;
import com.autolendio.autolendio_analytics.application.service.govdata.MarketSignalCalculator.ModelImports;
import com.autolendio.autolendio_analytics.domain.model.govdata.DepthTier;
import com.autolendio.autolendio_analytics.domain.model.govdata.ImportTrend;
import com.autolendio.autolendio_analytics.domain.model.govdata.MarketSignal;
import com.autolendio.autolendio_analytics.domain.model.govdata.SignalConfidence;
import com.autolendio.autolendio_analytics.domain.model.govdata.SignalExclusion;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MarketSignalCalculatorTest {

    private static final LocalDate AS_OF = LocalDate.of(2026, 10, 21);
    private static final LocalDate OLD = LocalDate.of(2025, 12, 1);

    private final MarketSignalCalculator calculator = new MarketSignalCalculator(MarketSignalPolicy.defaults());

    private final Map<String, ModelLiquidity> liquidity = new LinkedHashMap<>();
    private final Map<String, ModelImports> imports = new HashMap<>();
    private final Set<String> mapped = new HashSet<>();
    private final Map<String, Integer> floors = new HashMap<>();

    /** Adds a model; P30/MDS of the four "market" fillers put the market median at P30 30%, MDS 100 days. */
    private void model(String model, int active, int sold90, double p30, double stale, long imports12, long prev12,
                       long shifted12, long last6) {
        String key = ModelLiquidityCalculator.key("make", model);
        liquidity.put(key, new ModelLiquidity("make", model, sold90, active, 50.0, p30, 1.0,
                sold90 == 0 ? Double.POSITIVE_INFINITY : active / (sold90 / 90.0), stale, OLD));
        imports.put(key, new ModelImports(imports12, shifted12, last6, prev12));
        mapped.add(key);
    }

    private void marketFillers() {
        // MDS 100 (active 100, sold 90), P30 30 each: they set the medians and get no signal themselves.
        for (int i = 0; i < 4; i++) {
            model("filler" + i, 100, 90, 30, 40, 240, 240, 240, 120);
        }
    }

    private ModelSignalView only(String model, Evaluation earlier) {
        Evaluation now = calculator.evaluate(new Inputs(AS_OF, liquidity, imports, mapped, floors, 200_000, 200_000));
        return calculator.withStability(now, earlier).stream()
                .filter(m -> m.model().equals(model)).findFirst().orElseThrow();
    }

    private ModelSignalView only(String model) {
        return only(model, null);
    }

    @Test
    void thinCoverFastAndHeavilyImportedIsStock() {
        marketFillers();
        // cover = 300 / (1200/12) = 3.0 in every window
        model("rav4", 300, 300, 40, 35, 1200, 1200, 1200, 600);

        ModelSignalView m = only("rav4");

        assertEquals(MarketSignal.STOCK, m.signal());
        assertEquals(3.0, m.supplyCoverMonths());
        assertEquals(DepthTier.THIN, m.depthTier());
    }

    @Test
    void stockNeedsThinCoverInEveryImportWindow() {
        marketFillers();
        // Last six months fell: 400 a year annualised → cover 9 on that window.
        model("corolla", 300, 300, 40, 35, 1200, 1200, 1200, 200);

        assertNull(only("corolla").signal());
    }

    @Test
    void stockNeedsP30AboveTheMarket() {
        marketFillers();
        model("slowish", 300, 300, 29, 35, 1200, 1200, 1200, 600);

        assertNull(only("slowish").signal());
    }

    @Test
    void manyDaysOfSupplyIsAvoid() {
        marketFillers();
        // 360 live, 90 sold in 90 days → 360 days of supply
        model("civic", 360, 90, 26, 73, 900, 1100, 900, 450);

        assertEquals(MarketSignal.AVOID, only("civic").signal());
    }

    @Test
    void saturatedAndMostlyStaleIsAvoidEvenAtNormalSpeed() {
        marketFillers();
        // cover = 120 / (140/12) ≈ 10.3; MDS 120; stale 62%
        model("a1", 120, 90, 25, 62, 140, 140, 140, 70);

        ModelSignalView m = only("a1");
        assertEquals(DepthTier.SATURATED, m.depthTier());
        assertEquals(MarketSignal.AVOID, m.signal());
    }

    @Test
    void risingImportsWithSlowSellingIsWatchButRisingAloneIsNot() {
        marketFillers();
        // +50% vs flat market, MDS 135 ≥ 1.25 × 100
        model("gclass", 150, 100, 25, 50, 600, 400, 600, 300);
        // +50% but fast
        model("niro", 100, 150, 45, 25, 600, 400, 600, 300);

        assertEquals(ImportTrend.UP, only("gclass").importTrend());
        assertEquals(MarketSignal.WATCH, only("gclass").signal());
        assertEquals(MarketSignal.STOCK, only("niro").signal());
    }

    @Test
    void smallVolumeFastModelIsNiche() {
        marketFillers();
        model("id4", 60, 90, 43, 30, 250, 100, 250, 125);

        ModelSignalView m = only("id4");
        assertEquals(MarketSignal.NICHE, m.signal());
        assertNull(m.importTrendPct(), "no trend below the STOCK volume");
    }

    @Test
    void exclusionsComeBeforeAnySignal() {
        marketFillers();
        model("golf", 600, 500, 32, 48, 11_000, 11_000, 11_000, 5_500);
        floors.put(ModelLiquidityCalculator.key("make", "golf"), 2015);
        model("rav4", 300, 300, 40, 35, 1200, 1200, 1200, 600);
        floors.put(ModelLiquidityCalculator.key("make", "rav4"), 2005);
        model("tiny", 50, 20, 40, 30, 100, 100, 100, 50);
        model("unmapped", 50, 50, 40, 30, 0, 0, 0, 0);
        mapped.remove(ModelLiquidityCalculator.key("make", "unmapped"));
        model("thin", 20, 50, 40, 30, 600, 600, 600, 300);

        assertEquals(SignalExclusion.SCOPE_FLOOR, only("golf").exclusion());
        assertNull(only("golf").supplyCoverMonths());
        assertEquals(MarketSignal.STOCK, only("rav4").signal(), "a 2005 floor is full scope");
        assertEquals(SignalExclusion.LOW_IMPORTS, only("tiny").exclusion());
        assertEquals(SignalExclusion.UNMAPPED, only("unmapped").exclusion());
        assertEquals(SignalExclusion.THIN_LISTINGS, only("thin").exclusion());
    }

    @Test
    void recentlyOnboardedModelIsExcluded() {
        marketFillers();
        model("new", 300, 300, 40, 35, 1200, 1200, 1200, 600);
        String key = ModelLiquidityCalculator.key("make", "new");
        ModelLiquidity l = liquidity.get(key);
        liquidity.put(key, new ModelLiquidity(l.make(), l.model(), l.sold90(), l.active(), l.str90Pct(), l.p30Pct(),
                l.p30SePct(), l.mdsDays(), l.stale90Pct(), AS_OF.minusDays(60)));

        assertEquals(SignalExclusion.NEW_MODEL, only("new").exclusion());
    }

    @Test
    void highConfidenceNeedsTheSameSignalFourWeeksEarlierAndASolidSample() {
        marketFillers();
        model("rav4", 300, 300, 40, 35, 1200, 1200, 1200, 600);
        Evaluation earlier = calculator.evaluate(new Inputs(AS_OF.minusDays(28), liquidity, imports, mapped, floors,
                200_000, 200_000));

        ModelSignalView stable = only("rav4", earlier);
        ModelSignalView firstSeen = only("rav4", null);

        assertEquals(SignalConfidence.HIGH, stable.confidence());
        assertEquals(MarketSignal.STOCK, stable.signal28dAgo());
        assertEquals(SignalConfidence.MEDIUM, firstSeen.confidence());
    }

    @Test
    void trendArrowOnlyBeyondCountingNoise() {
        assertEquals(ImportTrend.STABLE, MarketSignalCalculator.direction(12, 800));
        assertEquals(ImportTrend.UP, MarketSignalCalculator.direction(12, 1500));
        assertEquals(ImportTrend.DOWN, MarketSignalCalculator.direction(-16, 800));
    }

    @Test
    void medianOfEvenAndOddLists() {
        assertEquals(2.0, MarketSignalCalculator.median(List.of(3.0, 1.0, 2.0)));
        assertEquals(2.5, MarketSignalCalculator.median(List.of(4.0, 1.0, 2.0, 3.0)));
        assertNull(MarketSignalCalculator.median(List.of()));
    }
}
