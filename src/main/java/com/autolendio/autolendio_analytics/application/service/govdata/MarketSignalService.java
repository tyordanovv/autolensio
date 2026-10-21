package com.autolendio.autolendio_analytics.application.service.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.MarketDepthView;
import com.autolendio.autolendio_analytics.application.dto.govdata.MarketSignalRun;
import com.autolendio.autolendio_analytics.application.dto.govdata.MarketSignalsView;
import com.autolendio.autolendio_analytics.application.dto.govdata.MarketTrendsView;
import com.autolendio.autolendio_analytics.application.dto.govdata.MixTile;
import com.autolendio.autolendio_analytics.application.dto.govdata.ModelCount;
import com.autolendio.autolendio_analytics.application.dto.govdata.ModelSignalView;
import com.autolendio.autolendio_analytics.application.dto.govdata.MonthlyCount;
import com.autolendio.autolendio_analytics.application.dto.govdata.ScrapeScope;
import com.autolendio.autolendio_analytics.application.service.govdata.MarketSignalCalculator.Evaluation;
import com.autolendio.autolendio_analytics.application.service.govdata.MarketSignalCalculator.Inputs;
import com.autolendio.autolendio_analytics.application.service.govdata.MarketSignalCalculator.ModelImports;
import com.autolendio.autolendio_analytics.domain.model.govdata.MarketSignal;
import com.autolendio.autolendio_analytics.domain.model.govdata.RegistrationMeasure;
import com.autolendio.autolendio_analytics.domain.model.govdata.SignalConfidence;
import com.autolendio.autolendio_analytics.domain.model.govdata.VehicleCondition;
import com.autolendio.autolendio_analytics.domain.port.in.govdata.MarketSignalAdminUseCase;
import com.autolendio.autolendio_analytics.domain.port.in.govdata.MarketSignalsUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.GovRegistrationQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.MarketListingQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.MarketSignalPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * "Пазарни сигнали": national used imports (МВР) against mobile.bg liquidity, per catalog model.
 *
 * <p>A run measures liquidity as of one date and compares it with the 12 complete МВР months before that date's
 * month, so a run never looks ahead of the listings it describes. The same rules are applied again with liquidity
 * reconstructed {@code stabilityLookbackDays} earlier; a signal only reaches HIGH confidence when both agree.
 * Runs are stored append-only and the screen always reads the newest, so "Обновено" is the run's as-of date.
 *
 * <p>Model level only, like everything МВР: the registry has no generation or model year, and none of these
 * numbers ever mixes into a generation's own stats.
 */
@Service
@Slf4j
public class MarketSignalService implements MarketSignalsUseCase, MarketSignalAdminUseCase {

    private final GovRegistrationQueryPort registrations;
    private final MarketListingQueryPort listings;
    private final MarketSignalPort store;
    private final MarketSignalPolicy policy;
    private final MarketSignalCalculator calculator;
    private final double minConfidence;
    private final Clock clock;

    @Autowired
    public MarketSignalService(GovRegistrationQueryPort registrations, MarketListingQueryPort listings,
                               MarketSignalPort store, MarketSignalPolicy policy,
                               @Value("${app.govdata.alias-auto-min-confidence:0.85}") double minConfidence) {
        this(registrations, listings, store, policy, minConfidence, Clock.system(ZoneId.of("Europe/Sofia")));
    }

    MarketSignalService(GovRegistrationQueryPort registrations, MarketListingQueryPort listings,
                        MarketSignalPort store, MarketSignalPolicy policy, double minConfidence, Clock clock) {
        this.registrations = registrations;
        this.listings = listings;
        this.store = store;
        this.policy = policy;
        this.calculator = new MarketSignalCalculator(policy);
        this.minConfidence = minConfidence;
        this.clock = clock;
    }

    // ── dealer reads ────────────────────────────────────────────────────────

    @Override
    public MarketSignalsView signals() {
        Optional<MarketSignalRun> latest = store.findLatest();
        if (latest.isEmpty()) {
            return new MarketSignalsView(null, null, null, null, null, null, List.of(), List.of(), List.of(),
                    List.of(), MarketTrendsView.empty(), GovMarketQueryService.SOURCE_NOTE);
        }
        MarketSignalRun run = latest.get();
        return new MarketSignalsView(run.asOf(), run.computedAt(), run.importsFrom(), run.importsTo(),
                run.marketP30Pct(), run.medianMdsDays(),
                withSignal(run, MarketSignal.STOCK, byP30()),
                withSignal(run, MarketSignal.AVOID, Comparator.comparing(
                        (ModelSignalView m) -> m.mdsDays() == null ? Integer.MAX_VALUE : m.mdsDays()).reversed()),
                withSignal(run, MarketSignal.NICHE, byP30()),
                withSignal(run, MarketSignal.WATCH, Comparator.comparing(
                        (ModelSignalView m) -> m.importTrendPct() == null ? 0 : m.importTrendPct()).reversed()),
                run.trends(), GovMarketQueryService.SOURCE_NOTE);
    }

    @Override
    public MarketDepthView depth() {
        return store.findLatest()
                .map(run -> new MarketDepthView(run.asOf(), run.importsTo(), run.models(), GovMarketQueryService.SOURCE_NOTE))
                .orElseGet(() -> new MarketDepthView(null, null, List.of(), GovMarketQueryService.SOURCE_NOTE));
    }

    private static Comparator<ModelSignalView> byP30() {
        return Comparator.comparing((ModelSignalView m) -> m.p30Pct() == null ? 0 : m.p30Pct()).reversed();
    }

    /** HIGH before MEDIUM, then by the kind's own strength. */
    private static List<ModelSignalView> withSignal(MarketSignalRun run, MarketSignal signal,
                                                    Comparator<ModelSignalView> strength) {
        return run.models().stream()
                .filter(m -> m.signal() == signal)
                .sorted(Comparator.comparing((ModelSignalView m) -> m.confidence() != SignalConfidence.HIGH)
                        .thenComparing(strength))
                .toList();
    }

    // ── computation ─────────────────────────────────────────────────────────

    @Override
    public MarketSignalRun compute(LocalDate asOf, boolean persist, String trigger) {
        if (persist && store.existsForAsOf(asOf)) {
            throw new IllegalStateException("A market-signal run as of " + asOf + " already exists");
        }
        LocalDate latestMonth = registrations.findLatestMonth()
                .orElseThrow(() -> new IllegalStateException("No МВР registrations ingested yet"));
        Map<String, Integer> floors = new HashMap<>();
        for (ScrapeScope scope : listings.scrapeScopes()) {
            if (scope.floorYear() != null) {
                floors.put(ModelLiquidityCalculator.key(scope.make(), scope.model()), scope.floorYear());
            }
        }
        java.util.Set<String> mapped = registrations.findMappedModelKeys(minConfidence);

        Window now = window(asOf, latestMonth);
        if (!hasHistory(now)) {
            throw new IllegalStateException("МВР history before " + now.to() + " is incomplete (needs "
                    + MIN_HISTORY_MONTHS + " of the last 24 months); run the gov data backfill first");
        }
        Evaluation current = evaluate(asOf, now, floors, mapped);
        LocalDate earlierAsOf = asOf.minusDays(policy.stabilityLookbackDays());
        Evaluation earlier = evaluate(earlierAsOf, window(earlierAsOf, latestMonth), floors, mapped);

        List<ModelSignalView> models = calculator.withStability(current, earlier);
        MarketSignalRun run = new MarketSignalRun(
                null, asOf, now.from(), now.to(),
                round1(current.marketP30Pct()),
                current.medianMdsDays() == null ? null : (int) Math.round(current.medianMdsDays()),
                nationalUsed(now.from(), now.to()),
                round1(current.nationalTrendPct()),
                current.modelsEvaluated(),
                trigger,
                trends(now),
                Instant.now(clock),
                models);
        log.info("Market signals as of {} (imports {}..{}): {} models, {} signalled{}", asOf, now.from(), now.to(),
                models.size(), models.stream().filter(m -> m.signal() != null).count(), persist ? "" : " (not stored)");
        return persist ? store.save(run) : run;
    }

    @Override
    public Optional<MarketSignalRun> computeIfDue() {
        Optional<LocalDate> latestMonth = registrations.findLatestMonth();
        if (latestMonth.isEmpty()) {
            return Optional.empty();
        }
        LocalDate today = LocalDate.now(clock);
        LocalDate expectedImportsTo = window(today, latestMonth.get()).to();
        Optional<MarketSignalRun> last = store.findRecent(1).stream().findFirst();
        boolean due = last.isEmpty()
                || !YearMonth.from(last.get().asOf()).equals(YearMonth.from(today))
                || last.get().importsTo().isBefore(expectedImportsTo);
        if (!due || store.existsForAsOf(today)) {
            return Optional.empty();
        }
        if (!hasHistory(window(today, latestMonth.get()))) {
            // Fresh deploy before the backfill: the daily ingest only loads the newest month, and a run on one
            // month of imports would call every model LOW_IMPORTS and block this month's real run.
            log.warn("Market signals not computed: МВР history is incomplete, run the gov data backfill");
            return Optional.empty();
        }
        return Optional.of(compute(today, true, "SCHEDULED"));
    }

    @Override
    public List<MarketSignalRun> history(int limit) {
        return store.findRecent(Math.clamp(limit, 1, 120));
    }

    /** Months of national data the 24 months behind a run need (12 compared, 12 for the trend); a bridged gap may miss a few. */
    static final int MIN_HISTORY_MONTHS = 22;

    private boolean hasHistory(Window w) {
        long months = registrations.nationalMonthly(w.to().minusMonths(23)).stream()
                .filter(r -> !r.month().isAfter(w.to()))
                .map(MonthlyCount::month)
                .distinct()
                .count();
        return months >= MIN_HISTORY_MONTHS;
    }

    /** The 12 complete МВР months a date is compared with: never later than the month before it. */
    record Window(LocalDate from, LocalDate to) {
    }

    static Window window(LocalDate asOf, LocalDate latestMonth) {
        LocalDate cap = asOf.withDayOfMonth(1).minusMonths(1);
        LocalDate to = latestMonth.isBefore(cap) ? latestMonth : cap;
        return new Window(to.minusMonths(11), to);
    }

    private Evaluation evaluate(LocalDate asOf, Window w, Map<String, Integer> floors, java.util.Set<String> mapped) {
        LocalDate to = w.to();
        Map<String, Long> last12 = totals(to.minusMonths(11), to);
        Map<String, Long> shifted12 = totals(to.minusMonths(14), to.minusMonths(3));
        Map<String, Long> last6 = totals(to.minusMonths(5), to);
        Map<String, Long> prev12 = totals(to.minusMonths(23), to.minusMonths(12));
        Map<String, ModelImports> imports = new HashMap<>();
        for (String key : last12.keySet()) {
            imports.put(key, new ModelImports(last12.get(key), shifted12.getOrDefault(key, 0L),
                    last6.getOrDefault(key, 0L), prev12.getOrDefault(key, 0L)));
        }
        return calculator.evaluate(new Inputs(asOf,
                ModelLiquidityCalculator.byModel(listings.listingObservations(asOf)),
                imports, mapped, floors,
                nationalUsed(to.minusMonths(11), to),
                nationalUsed(to.minusMonths(23), to.minusMonths(12))));
    }

    private Map<String, Long> totals(LocalDate from, LocalDate to) {
        return registrations.modelTotals(from, to, VehicleCondition.USED, minConfidence).stream()
                .collect(Collectors.toMap(c -> ModelLiquidityCalculator.key(c.make(), c.model()),
                        ModelCount::registrations, Long::sum));
    }

    private long nationalUsed(LocalDate from, LocalDate to) {
        return registrations.nationalMonthly(from).stream()
                .filter(r -> r.condition() == VehicleCondition.USED && !r.month().isAfter(to))
                .mapToLong(MonthlyCount::registrations)
                .sum();
    }

    // ── national trends ─────────────────────────────────────────────────────

    private MarketTrendsView trends(Window w) {
        Map<LocalDate, Long> monthly = new HashMap<>();
        registrations.nationalUsedSingleMonths().forEach((month, count) -> {
            if (!month.isAfter(w.to())) {
                monthly.put(month, count);
            }
        });
        MarketTrendsCalculator.Seasonality seasonality = MarketTrendsCalculator.seasonality(monthly);

        List<MixTile> mix = new ArrayList<>();
        Integer fuelBase = baselineYear(RegistrationMeasure.FUEL, w);
        var fuelNow = registrations.nationalUsedByFuel(w.from(), w.to());
        var fuelThen = fuelBase == null ? null
                : registrations.nationalUsedByFuel(LocalDate.of(fuelBase, 1, 1), LocalDate.of(fuelBase, 12, 1));
        for (String[] tile : new String[][]{{"HYBRID", "Хибрид"}, {"ELECTRIC", "Електрически"}, {"DIESEL", "Дизел"}}) {
            Double latest = MarketTrendsCalculator.fuelShare(fuelNow, tile[1]);
            if (latest != null) {
                Double base = fuelThen == null ? null : MarketTrendsCalculator.fuelShare(fuelThen, tile[1]);
                mix.add(new MixTile(tile[0], latest, base, base == null ? null : fuelBase));
            }
        }
        Integer ageBase = baselineYear(RegistrationMeasure.AGE, w);
        Double over10 = MarketTrendsCalculator.over10Share(
                registrations.nationalByDimension(RegistrationMeasure.AGE, w.from(), w.to()));
        if (over10 != null) {
            Double base = ageBase == null ? null : MarketTrendsCalculator.over10Share(registrations.nationalByDimension(
                    RegistrationMeasure.AGE, LocalDate.of(ageBase, 1, 1), LocalDate.of(ageBase, 12, 1)));
            mix.add(new MixTile("OVER_10_YEARS", over10, base, base == null ? null : ageBase));
        }
        return new MarketTrendsView(seasonality.factors(), seasonality.years(), mix);
    }

    /** The earliest complete year that ends before the run's window starts, or null. */
    private Integer baselineYear(RegistrationMeasure measure, Window w) {
        return registrations.completeYears(measure).stream()
                .filter(y -> LocalDate.of(y, 12, 1).isBefore(w.from()))
                .findFirst()
                .orElse(null);
    }

    private static Double round1(Double v) {
        return v == null ? null : Math.round(v * 10) / 10.0;
    }
}
