package com.autolendio.autolendio_analytics.application.service.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.EurostatObservation;
import com.autolendio.autolendio_analytics.application.dto.govdata.GovIngestStatusView;
import com.autolendio.autolendio_analytics.application.dto.govdata.RegistrationFlow;
import com.autolendio.autolendio_analytics.application.dto.govdata.SnapshotPeriod;
import com.autolendio.autolendio_analytics.application.dto.govdata.SnapshotRecord;
import com.autolendio.autolendio_analytics.application.dto.govdata.SourceDataset;
import com.autolendio.autolendio_analytics.domain.model.govdata.GovDataIngested;
import com.autolendio.autolendio_analytics.domain.model.govdata.RegistrationMeasure;
import com.autolendio.autolendio_analytics.domain.port.in.govdata.GovDataIngestUseCase;
import com.autolendio.autolendio_analytics.domain.port.in.govdata.GovModelAliasAdminUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.EurostatObservationPort;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.EurostatSourcePort;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.GovRegistrationCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.GovRegistrationQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.RegistrationSourcePort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Pulls МВР's monthly registration snapshots from data.egov.bg and stores them as monthly flows.
 *
 * <p>Each snapshot's tables are year-to-date, so a month is the snapshot minus the previous one of the same
 * year, both downloaded fresh. That makes every month independent of what was ingested before it: a
 * re-ingest, a backfill in any order, or a gap upstream all produce the same rows. When the previous month
 * is missing upstream, the diff runs against the nearest earlier snapshot and the row says how many months
 * it covers.
 *
 * <p>One ingest at a time, app-wide: the daily job and an admin backfill share {@link #running}.
 */
@Service
@Slf4j
public class GovDataIngestService implements GovDataIngestUseCase {

    static final String SOURCE = "MVR_REGISTRATIONS";

    private final RegistrationSourcePort source;
    private final GovRegistrationCommandPort commandPort;
    private final GovRegistrationQueryPort queryPort;
    private final GovModelAliasAdminUseCase aliases;
    private final EurostatSourcePort eurostat;
    private final EurostatObservationPort eurostatStore;
    private final ExecutorService executor;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    private final AtomicBoolean running = new AtomicBoolean(false);
    private volatile RunState state = RunState.idle();

    @Autowired
    public GovDataIngestService(RegistrationSourcePort source, GovRegistrationCommandPort commandPort,
                                GovRegistrationQueryPort queryPort, GovModelAliasAdminUseCase aliases,
                                EurostatSourcePort eurostat, EurostatObservationPort eurostatStore,
                                ApplicationEventPublisher events) {
        this(source, commandPort, queryPort, aliases, eurostat, eurostatStore,
                Executors.newSingleThreadExecutor(runnable -> {
                    Thread thread = new Thread(runnable, "gov-data-ingest");
                    thread.setDaemon(true);
                    return thread;
                }),
                Clock.systemUTC(), events);
    }

    GovDataIngestService(RegistrationSourcePort source, GovRegistrationCommandPort commandPort,
                         GovRegistrationQueryPort queryPort, GovModelAliasAdminUseCase aliases,
                         EurostatSourcePort eurostat, EurostatObservationPort eurostatStore,
                         ExecutorService executor, Clock clock, ApplicationEventPublisher events) {
        this.source = source;
        this.commandPort = commandPort;
        this.queryPort = queryPort;
        this.aliases = aliases;
        this.eurostat = eurostat;
        this.eurostatStore = eurostatStore;
        this.executor = executor;
        this.clock = clock;
        this.events = events;
    }

    // ── use case ────────────────────────────────────────────────────────────

    @Override
    public GovIngestStatusView ingestNew(String trigger) {
        if (!running.compareAndSet(false, true)) {
            log.info("Gov data ingest ({}) skipped: another run is in progress", trigger);
            return status();
        }
        try {
            List<Candidate> all = candidates();
            Set<String> ingested = queryPort.findIngestedDatasetUris(SOURCE);
            Optional<LocalDate> latestIngested = all.stream()
                    .filter(c -> ingested.contains(c.dataset().uri()))
                    .map(c -> c.period().to())
                    .max(Comparator.naturalOrder());

            List<Candidate> targets = latestIngested
                    .map(latest -> all.stream()
                            .filter(c -> c.period().to().isAfter(latest) && !ingested.contains(c.dataset().uri()))
                            .toList())
                    .orElseGet(() -> all.isEmpty() ? List.of() : List.of(all.get(all.size() - 1)));

            run(trigger, targets, all);
        } catch (RuntimeException e) {
            log.error("Gov data ingest ({}) failed: {}", trigger, e.getMessage(), e);
            state = state.failed(e.getMessage(), Instant.now(clock));
        } finally {
            running.set(false);
        }
        return status();
    }

    @Override
    public GovIngestStatusView startBackfill(YearMonth from) {
        if (!running.compareAndSet(false, true)) {
            throw new IllegalStateException("A government data ingest is already running");
        }
        try {
            List<Candidate> all = candidates();
            Set<String> ingested = queryPort.findIngestedDatasetUris(SOURCE);
            LocalDate start = from.atDay(1);
            List<Candidate> targets = all.stream()
                    .filter(c -> !c.period().to().isBefore(start) && !ingested.contains(c.dataset().uri()))
                    .toList();
            state = RunState.started("BACKFILL " + from, targets.size(), Instant.now(clock));
            executor.submit(() -> {
                try {
                    run("BACKFILL " + from, targets, all);
                } catch (RuntimeException e) {
                    log.error("Gov data backfill failed: {}", e.getMessage(), e);
                    state = state.failed(e.getMessage(), Instant.now(clock));
                } finally {
                    running.set(false);
                }
            });
        } catch (RuntimeException e) {
            running.set(false);
            throw e;
        }
        return status();
    }

    @Override
    public GovIngestStatusView status() {
        RunState s = state;
        return new GovIngestStatusView(running.get(), s.trigger(), s.processed(), s.total(), s.startedAt(),
                s.finishedAt(), s.lastError(), queryPort.findRecentSnapshots(12));
    }

    // ── run ─────────────────────────────────────────────────────────────────

    private void run(String trigger, List<Candidate> targets, List<Candidate> all) {
        state = RunState.started(trigger, targets.size(), Instant.now(clock));
        log.info("Gov data ingest ({}): {} snapshot(s) to ingest", trigger, targets.size());

        TableCache cache = new TableCache();
        String lastError = null;
        int ingested = 0;
        for (Candidate target : targets) {
            try {
                ingestOne(target, all, cache);
                ingested++;
            } catch (RuntimeException e) {
                lastError = target.dataset().name() + ": " + e.getMessage();
                log.error("Gov data ingest of '{}' failed: {}", target.dataset().name(), e.getMessage(), e);
                commandPort.saveSnapshotOutcome(record(target, SnapshotRecord.Status.FAILED, 0, e.getMessage()));
            }
            state = state.progressed();
        }

        if (!targets.isEmpty()) {
            try {
                int suggested = aliases.suggestMissing();
                log.info("Gov data ingest ({}): {} new raw model string(s) given an alias suggestion", trigger, suggested);
            } catch (RuntimeException e) {
                log.error("Alias suggestion after gov data ingest failed: {}", e.getMessage(), e);
            }
        }
        state = state.finished(lastError, Instant.now(clock));
        if (ingested > 0) {
            // Failure-isolated: a listener (market signals) must never mark the ingest itself as failed.
            try {
                events.publishEvent(new GovDataIngested(trigger, ingested));
            } catch (RuntimeException e) {
                log.error("Listeners of gov data ingest ({}) failed: {}", trigger, e.getMessage(), e);
            }
        }
    }

    private void ingestOne(Candidate target, List<Candidate> all, TableCache cache) {
        SnapshotPeriod period = target.period();
        Map<RegistrationMeasure, RegistrationTableParser.ParsedTable> current = cache.tables(target, source);

        Candidate previous = null;
        int monthsCovered;
        if (period.coversSingleMonth() || period.from().getDayOfYear() != 1) {
            monthsCovered = monthsBetween(period.from(), period.to()) + 1;
        } else {
            previous = all.stream()
                    .filter(c -> c.period().from().equals(period.from()) && c.period().to().isBefore(period.to()))
                    .max(Comparator.comparing(c -> c.period().to()))
                    .orElse(null);
            monthsCovered = previous == null
                    ? monthsBetween(period.from(), period.to()) + 1
                    : monthsBetween(previous.period().to(), period.to());
        }
        Map<RegistrationMeasure, RegistrationTableParser.ParsedTable> before =
                previous == null ? Map.of() : cache.tables(previous, source);

        List<RegistrationFlow> flows = new ArrayList<>();
        Set<RegistrationMeasure> measures = EnumSet.noneOf(RegistrationMeasure.class);
        List<String> notes = new ArrayList<>();
        for (Map.Entry<RegistrationMeasure, RegistrationTableParser.ParsedTable> entry : current.entrySet()) {
            RegistrationMeasure measure = entry.getKey();
            RegistrationTableParser.ParsedTable table = entry.getValue();
            table.warnings().forEach(w -> notes.add(measure + ": " + w));

            if (!table.usable()) {
                notes.add(measure + ": table unreadable, this month is left without it");
                continue;
            }
            if (previous != null && (!before.containsKey(measure) || !before.get(measure).usable())) {
                // Diffing against a missing or unreadable baseline would store the whole year-to-date as
                // one month. Leaving the month out is honest; a wrong number is not.
                notes.add(measure + ": the previous snapshot has no readable table, so this month cannot be derived for it");
                continue;
            }
            RegistrationFlowCalculator.Result result = RegistrationFlowCalculator.diff(
                    table.counts(), previous == null ? null : before.get(measure).counts());
            if (result.clampedCells() > 0) {
                notes.add(measure + ": " + result.clampedCells() + " cell(s) fell since the previous snapshot, counted as 0");
            }
            flows.addAll(result.flows());
            measures.add(measure);
        }
        if (monthsCovered > 1 && previous != null) {
            notes.add("previous monthly snapshot missing upstream: these flows cover " + monthsCovered + " months");
        }

        commandPort.saveIngestedSnapshot(
                record(target, SnapshotRecord.Status.INGESTED, flows.size(), notes.isEmpty() ? null : String.join("\n", notes)),
                period.lastMonth(), monthsCovered, measures, flows);
        log.info("Ingested МВР snapshot '{}' ({} → {}): {} flow rows over {}",
                target.dataset().name(), period.from(), period.to(), flows.size(), measures);
    }

    // ── candidates ──────────────────────────────────────────────────────────

    record Candidate(SourceDataset dataset, SnapshotPeriod period, Map<RegistrationMeasure, String> resources) {
    }

    /**
     * Every snapshot that carries a make/model first-registration table, one per period (the most recently
     * updated wins when МВР published a period twice), oldest first.
     */
    List<Candidate> candidates() {
        Map<LocalDate, Candidate> byPeriodEnd = new TreeMap<>();
        for (SourceDataset dataset : source.listRegistrationDatasets()) {
            Map<RegistrationMeasure, String> resources = new EnumMap<>(RegistrationMeasure.class);
            for (SourceDataset.SourceResource resource : dataset.resources()) {
                RegistrationTableParser.classify(resource.name()).ifPresent(m -> resources.putIfAbsent(m, resource.uri()));
            }
            if (!resources.containsKey(RegistrationMeasure.FIRST_REG)) {
                continue;
            }
            Optional<SnapshotPeriod> period = SnapshotPeriodResolver.resolve(dataset);
            if (period.isEmpty()) {
                log.warn("МВР dataset '{}' has no recognisable period, skipped", dataset.name());
                continue;
            }
            Candidate candidate = new Candidate(dataset, period.get(), resources);
            byPeriodEnd.merge(period.get().to(), candidate, GovDataIngestService::newerOf);
        }
        return new ArrayList<>(byPeriodEnd.values());
    }

    private static Candidate newerOf(Candidate a, Candidate b) {
        Instant ua = a.dataset().updatedAt();
        Instant ub = b.dataset().updatedAt();
        if (ua == null) return b;
        if (ub == null) return a;
        return ub.isAfter(ua) ? b : a;
    }

    private SnapshotRecord record(Candidate c, SnapshotRecord.Status status, int flowRows, String notes) {
        return new SnapshotRecord(null, SOURCE, c.dataset().uri(), c.dataset().name(), c.dataset().updatedAt(),
                c.period().from(), c.period().to(), status, flowRows, notes, Instant.now(clock));
    }

    private static int monthsBetween(LocalDate from, LocalDate to) {
        return (int) ChronoUnit.MONTHS.between(YearMonth.from(from), YearMonth.from(to));
    }

    /**
     * Keeps the parsed tables of the last two snapshots, so a backfill walking month by month downloads each
     * snapshot once rather than twice (once as "current", once as the next month's "previous").
     */
    private static final class TableCache {

        private final Map<String, Map<RegistrationMeasure, RegistrationTableParser.ParsedTable>> byDataset =
                new LinkedHashMap<>(4, 0.75f, true) {
                    @Override
                    protected boolean removeEldestEntry(Map.Entry<String, Map<RegistrationMeasure, RegistrationTableParser.ParsedTable>> eldest) {
                        return size() > 2;
                    }
                };

        Map<RegistrationMeasure, RegistrationTableParser.ParsedTable> tables(Candidate candidate, RegistrationSourcePort source) {
            return byDataset.computeIfAbsent(candidate.dataset().uri(), uri -> {
                Map<RegistrationMeasure, RegistrationTableParser.ParsedTable> tables = new EnumMap<>(RegistrationMeasure.class);
                candidate.resources().forEach((measure, resourceUri) ->
                        tables.put(measure, RegistrationTableParser.parse(measure, source.fetchTable(resourceUri))));
                return tables;
            });
        }
    }

    private record RunState(String trigger, int processed, int total, Instant startedAt, Instant finishedAt, String lastError) {

        static RunState idle() {
            return new RunState(null, 0, 0, null, null, null);
        }

        static RunState started(String trigger, int total, Instant at) {
            return new RunState(trigger, 0, total, at, null, null);
        }

        RunState progressed() {
            return new RunState(trigger, processed + 1, total, startedAt, null, lastError);
        }

        RunState finished(String error, Instant at) {
            return new RunState(trigger, processed, total, startedAt, at, error);
        }

        RunState failed(String error, Instant at) {
            return new RunState(trigger, processed, total, startedAt, at, error);
        }
    }

    // ── Eurostat ────────────────────────────────────────────────────────────

    static final String FLEET_AGE = "road_eqs_carage";
    static final String FLEET_FUEL = "road_eqs_carpda";
    static final List<String> GEOS = List.of("BG", "EU27_2020");

    @Override
    public void refreshEurostat() {
        refreshDataset(FLEET_AGE, Map.of("geo", GEOS, "unit", List.of("NR")));
        refreshDataset(FLEET_FUEL, Map.of("geo", GEOS, "unit", List.of("NR"), "leg_form", List.of("TOTAL")));
    }

    private void refreshDataset(String dataset, Map<String, List<String>> filters) {
        try {
            int sinceYear = LocalDate.now(clock).getYear() - 6;
            Map<String, List<String>> withSince = new LinkedHashMap<>(filters);
            withSince.put("sinceTimePeriod", List.of(String.valueOf(sinceYear)));
            List<EurostatObservation> observations = eurostat.fetch(dataset, withSince);
            if (observations.isEmpty()) {
                log.warn("Eurostat returned no observations for {}; keeping the stored ones", dataset);
                return;
            }
            eurostatStore.replaceDataset(dataset, observations);
            log.info("Refreshed Eurostat {}: {} observations", dataset, observations.size());
        } catch (RuntimeException e) {
            log.error("Eurostat refresh of {} failed: {}", dataset, e.getMessage(), e);
        }
    }
}
