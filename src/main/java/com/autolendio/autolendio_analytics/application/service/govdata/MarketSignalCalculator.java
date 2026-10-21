package com.autolendio.autolendio_analytics.application.service.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.ModelLiquidity;
import com.autolendio.autolendio_analytics.application.dto.govdata.ModelSignalView;
import com.autolendio.autolendio_analytics.domain.model.govdata.DepthTier;
import com.autolendio.autolendio_analytics.domain.model.govdata.ImportTrend;
import com.autolendio.autolendio_analytics.domain.model.govdata.MarketSignal;
import com.autolendio.autolendio_analytics.domain.model.govdata.SignalConfidence;
import com.autolendio.autolendio_analytics.domain.model.govdata.SignalExclusion;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The signal rules, as pure functions over one as-of date's liquidity and import counts.
 *
 * <p>Supply cover (live listings ÷ monthly national used imports) is the one import-based number with
 * predictive value in the research: thin cover sold 58% in 90 days against 44% for saturated, and it held after
 * price, age and live-stock controls. Import volume alone and the import trend did not predict faster selling;
 * a rising trend actually went with <em>faster</em> selling, which is why WATCH needs slow liquidity on top.
 *
 * <ul>
 *   <li><b>STOCK</b>: at least {@code stockMinImports} a year, cover ≤ {@code thinCoverMonths} in all three import
 *       windows (last 12 months, 12 months ending a quarter earlier, last 6 months annualised), and P30 above the
 *       market median.</li>
 *   <li><b>AVOID</b>: days of supply ≥ {@code avoidMdsDays}, or SATURATED with ≥ {@code avoidStalePct}% of
 *       listings older than 90 days.</li>
 *   <li><b>WATCH</b>: imports rising beyond their noise and ≥ {@code watchTrendPct}% faster than the market, while
 *       days of supply are ≥ {@code watchMdsFactor} × the market median.</li>
 *   <li><b>NICHE</b>: below the STOCK volume, not SATURATED, P30 above the market and days of supply at or under the
 *       market median.</li>
 * </ul>
 * First match in that order of severity: AVOID, WATCH, STOCK, NICHE. Excluded models get neither cover nor signal.
 */
final class MarketSignalCalculator {

    /** z for a one-sided 90% bound: HIGH-confidence STOCK/NICHE needs P30 − z·SE above the market. */
    static final double Z_80 = 1.2816;

    /** Used imports per model over the four windows a run compares. */
    record ModelImports(long last12, long shifted12, long last6, long prev12) {
        static final ModelImports NONE = new ModelImports(0, 0, 0, 0);
    }

    record Inputs(LocalDate asOf, Map<String, ModelLiquidity> liquidity, Map<String, ModelImports> imports,
                  Set<String> mappedModels, Map<String, Integer> scopeFloors,
                  long nationalLast12, long nationalPrev12) {
    }

    /** One as-of date's verdicts, before stability across dates is known. */
    record Evaluation(Double marketP30Pct, Double medianMdsDays, Double nationalTrendPct, int modelsEvaluated,
                      List<Assessment> models) {
    }

    record Assessment(ModelLiquidity liquidity, ModelImports imports, Double importTrendPct, ImportTrend importTrend,
                      Double supplyCoverMonths, DepthTier depthTier, MarketSignal signal, SignalExclusion exclusion,
                      Integer scopeFloorYear) {
    }

    private final MarketSignalPolicy policy;

    MarketSignalCalculator(MarketSignalPolicy policy) {
        this.policy = policy;
    }

    Evaluation evaluate(Inputs in) {
        LocalDate coverageCutoff = in.asOf().minusDays(policy.minCoverageDays());

        // The market a model is compared against: every model with enough listings and coverage, floored or
        // not. A floor shifts what the national count means, not how fast the scraped cars sell.
        List<Double> p30s = new ArrayList<>();
        List<Double> mdss = new ArrayList<>();
        for (ModelLiquidity l : in.liquidity().values()) {
            if (l.active() >= policy.minActive() && l.sold90() > 0 && !l.coverageStart().isAfter(coverageCutoff)) {
                p30s.add(l.p30Pct());
                mdss.add(l.mdsDays());
            }
        }
        Double marketP30 = median(p30s);
        Double medianMds = median(mdss);
        Double nationalChange = in.nationalPrev12() > 0 ? (double) in.nationalLast12() / in.nationalPrev12() - 1 : null;

        List<Assessment> out = new ArrayList<>();
        for (Map.Entry<String, ModelLiquidity> e : in.liquidity().entrySet()) {
            String key = e.getKey();
            ModelLiquidity l = e.getValue();
            ModelImports imp = in.imports().getOrDefault(key, ModelImports.NONE);
            Integer floor = in.scopeFloors().get(key);
            Double trendPct = trendPct(imp, nationalChange);
            ImportTrend trend = trendPct == null ? null : direction(trendPct, imp.last12());

            SignalExclusion exclusion = exclusion(l, imp, floor, in.mappedModels().contains(key), coverageCutoff);
            if (exclusion != null) {
                out.add(new Assessment(l, imp, trendPct, trend, null, null, null, exclusion, floor));
                continue;
            }
            double cover = cover(l.active(), imp.last12());
            DepthTier tier = tier(cover);
            MarketSignal signal = signal(l, imp, cover, tier, trendPct, trend, marketP30, medianMds);
            out.add(new Assessment(l, imp, trendPct, trend, cover, tier, signal, null, floor));
        }
        return new Evaluation(marketP30, medianMds, nationalChange == null ? null : 100 * nationalChange,
                p30s.size(), out);
    }

    private SignalExclusion exclusion(ModelLiquidity l, ModelImports imp, Integer floor, boolean mapped,
                                      LocalDate coverageCutoff) {
        if (floor != null && floor > policy.maxScopeFloorYear()) {
            return SignalExclusion.SCOPE_FLOOR;
        }
        if (l.coverageStart() == null || l.coverageStart().isAfter(coverageCutoff)) {
            return SignalExclusion.NEW_MODEL;
        }
        if (!mapped) {
            return SignalExclusion.UNMAPPED;
        }
        if (imp.last12() < policy.minImports()) {
            return SignalExclusion.LOW_IMPORTS;
        }
        if (l.active() < policy.minActive()) {
            return SignalExclusion.THIN_LISTINGS;
        }
        return null;
    }

    private MarketSignal signal(ModelLiquidity l, ModelImports imp, double cover, DepthTier tier, Double trendPct,
                                ImportTrend trend, Double marketP30, Double medianMds) {
        double mds = l.mdsDays();
        boolean saturatedAndStale = tier == DepthTier.SATURATED && l.stale90Pct() != null
                && l.stale90Pct() >= policy.avoidStalePct();
        if (mds >= policy.avoidMdsDays() || saturatedAndStale) {
            return MarketSignal.AVOID;
        }
        if (trend == ImportTrend.UP && trendPct >= policy.watchTrendPct()
                && medianMds != null && mds >= policy.watchMdsFactor() * medianMds) {
            return MarketSignal.WATCH;
        }
        boolean fast = marketP30 != null && l.p30Pct() > marketP30;
        if (fast && imp.last12() >= policy.stockMinImports()
                && cover <= policy.thinCoverMonths()
                && cover(l.active(), imp.shifted12()) <= policy.thinCoverMonths()
                && cover(l.active(), imp.last6() * 2) <= policy.thinCoverMonths()) {
            return MarketSignal.STOCK;
        }
        if (fast && imp.last12() < policy.stockMinImports() && tier != DepthTier.SATURATED
                && medianMds != null && mds <= medianMds) {
            return MarketSignal.NICHE;
        }
        return null;
    }

    /**
     * Pairs today's verdicts with the ones from four weeks earlier. HIGH needs the signal to agree with that
     * earlier reconstruction, a large sample on both sides, and for the speed-based signals a P30 whose lower
     * bound still beats the market; anything else signalled is MEDIUM.
     */
    List<ModelSignalView> withStability(Evaluation now, Evaluation earlier) {
        Map<String, MarketSignal> before = new java.util.HashMap<>();
        if (earlier != null) {
            for (Assessment a : earlier.models()) {
                if (a.signal() != null) {
                    before.put(ModelLiquidityCalculator.key(a.liquidity().make(), a.liquidity().model()), a.signal());
                }
            }
        }
        List<ModelSignalView> out = new ArrayList<>();
        for (Assessment a : now.models()) {
            ModelLiquidity l = a.liquidity();
            MarketSignal prior = before.get(ModelLiquidityCalculator.key(l.make(), l.model()));
            SignalConfidence confidence = null;
            if (a.signal() != null) {
                boolean stable = a.signal() == prior;
                boolean sampled = l.sold90() >= policy.highMinSample() && l.active() >= policy.highMinSample();
                boolean speedHolds = switch (a.signal()) {
                    case STOCK, NICHE -> now.marketP30Pct() != null
                            && l.p30Pct() - Z_80 * l.p30SePct() > now.marketP30Pct();
                    case AVOID, WATCH -> true;
                };
                confidence = stable && sampled && speedHolds ? SignalConfidence.HIGH : SignalConfidence.MEDIUM;
            }
            out.add(new ModelSignalView(
                    l.make(), l.model(),
                    a.imports().last12(), a.imports().prev12(),
                    round1(a.importTrendPct()), a.importTrend(),
                    l.active(), l.sold90(),
                    round1(l.str90Pct()), round1(l.p30Pct()), round2(l.p30SePct()),
                    Double.isInfinite(l.mdsDays()) ? null : (int) Math.round(l.mdsDays()),
                    round1(l.stale90Pct()),
                    round1(a.supplyCoverMonths()), a.depthTier(),
                    a.signal(), confidence, prior,
                    a.exclusion(), a.scopeFloorYear(), l.coverageStart()));
        }
        return out;
    }

    // ── helpers ─────────────────────────────────────────────────────────────

    static double cover(int active, long importsPerYear) {
        return importsPerYear <= 0 ? Double.POSITIVE_INFINITY : active / (importsPerYear / 12.0);
    }

    DepthTier tier(double cover) {
        if (cover <= policy.thinCoverMonths()) {
            return DepthTier.THIN;
        }
        return cover <= policy.saturatedCoverMonths() ? DepthTier.NORMAL : DepthTier.SATURATED;
    }

    /** Market-relative change, or null below the volume where a yearly change is more than counting noise. */
    private Double trendPct(ModelImports imp, Double nationalChange) {
        if (nationalChange == null || imp.last12() < policy.stockMinImports() || imp.prev12() < policy.minTrendBase()) {
            return null;
        }
        double modelChange = (double) imp.last12() / imp.prev12() - 1;
        return 100 * ((1 + modelChange) / (1 + nationalChange) - 1);
    }

    /**
     * An arrow only beyond the 95% half-width the research measured for a 12-month count of that size
     * (±15% at 300–1,000 a year, ±11% above); everything inside it is STABLE.
     */
    static ImportTrend direction(double trendPct, long last12) {
        double halfWidth = last12 >= 1000 ? 11 : 15;
        if (trendPct > halfWidth) {
            return ImportTrend.UP;
        }
        return trendPct < -halfWidth ? ImportTrend.DOWN : ImportTrend.STABLE;
    }

    static Double median(List<Double> values) {
        if (values.isEmpty()) {
            return null;
        }
        List<Double> sorted = values.stream().sorted().toList();
        int n = sorted.size();
        return n % 2 == 1 ? sorted.get(n / 2) : (sorted.get(n / 2 - 1) + sorted.get(n / 2)) / 2;
    }

    private static Double round1(Double v) {
        return v == null || v.isInfinite() || v.isNaN() ? null : Math.round(v * 10) / 10.0;
    }

    private static Double round2(Double v) {
        return v == null || v.isInfinite() || v.isNaN() ? null : Math.round(v * 100) / 100.0;
    }
}
