package com.autolendio.autolendio_analytics.application.service.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.ConfirmAliasCommand;
import com.autolendio.autolendio_analytics.application.dto.govdata.GovCoverageView;
import com.autolendio.autolendio_analytics.application.dto.govdata.RawModelKey;
import com.autolendio.autolendio_analytics.application.dto.govdata.RawModelVolume;
import com.autolendio.autolendio_analytics.domain.model.car.CarGeneration;
import com.autolendio.autolendio_analytics.domain.model.govdata.AliasStatus;
import com.autolendio.autolendio_analytics.domain.model.govdata.ModelAlias;
import com.autolendio.autolendio_analytics.domain.port.in.govdata.GovModelAliasAdminUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.car.CarGenerationQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.GovRegistrationQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.ModelAliasPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The mapping between МВР's free-text make/model strings and our car catalog, and the review flow over it.
 * Suggestions come from {@link ModelAliasSuggester}; an admin's CONFIRMED or REJECTED decision is final and
 * no later suggestion run overwrites it.
 */
@Service
@Slf4j
public class GovModelAliasService implements GovModelAliasAdminUseCase {

    private static final int COVERAGE_REVIEW_QUEUE = 50;
    private static final int ALL_ROWS = 100_000;

    private final ModelAliasPort aliasPort;
    private final GovRegistrationQueryPort queryPort;
    private final CarGenerationQueryPort catalog;
    private final double minConfidence;
    private final Clock clock;

    @Autowired
    public GovModelAliasService(ModelAliasPort aliasPort, GovRegistrationQueryPort queryPort,
                                CarGenerationQueryPort catalog,
                                @Value("${app.govdata.alias-auto-min-confidence:0.85}") double minConfidence) {
        this(aliasPort, queryPort, catalog, minConfidence, Clock.systemUTC());
    }

    GovModelAliasService(ModelAliasPort aliasPort, GovRegistrationQueryPort queryPort, CarGenerationQueryPort catalog,
                         double minConfidence, Clock clock) {
        this.aliasPort = aliasPort;
        this.queryPort = queryPort;
        this.catalog = catalog;
        this.minConfidence = minConfidence;
        this.clock = clock;
    }

    @Override
    public List<RawModelVolume> listAliases(AliasStatus status, String query, int page, int size) {
        int pageSize = Math.clamp(size, 1, 200);
        Window window = window(12);
        return aliasPort.findWithVolume(status, blankToNull(query), window.from(), window.to(),
                pageSize, Math.max(0, page) * pageSize);
    }

    @Override
    public void confirm(ConfirmAliasCommand command) {
        CatalogTarget target = catalogTarget(command.make(), command.model())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Not in the car catalog: " + command.make() + " " + command.model()));
        ModelAlias current = aliasPort.find(command.makeRaw(), command.modelRaw())
                .orElseGet(() -> ModelAlias.unmatched(command.makeRaw(), command.modelRaw()));
        aliasPort.saveAll(List.of(current.confirmedAs(target.make(), target.model(), command.adminId(), Instant.now(clock))));
        log.info("Admin {} mapped МВР '{}' / '{}' to {} {}", command.adminId(), command.makeRaw(), command.modelRaw(),
                target.make(), target.model());
    }

    @Override
    public void reject(String makeRaw, String modelRaw, String adminId) {
        ModelAlias current = aliasPort.find(makeRaw, modelRaw)
                .orElseThrow(() -> new NotFoundException("No such МВР make/model: " + makeRaw + " / " + modelRaw));
        aliasPort.saveAll(List.of(current.rejected(adminId, Instant.now(clock))));
        log.info("Admin {} rejected the mapping of МВР '{}' / '{}'", adminId, makeRaw, modelRaw);
    }

    @Override
    public int suggestMissing() {
        List<RawModelKey> missing = aliasPort.findRawModelsWithoutAlias();
        if (missing.isEmpty()) {
            return 0;
        }
        ModelAliasSuggester suggester = suggester();
        List<ModelAlias> aliases = missing.stream().map(key -> suggest(suggester, key)).toList();
        aliasPort.saveAll(aliases);
        return aliases.size();
    }

    @Override
    public int resuggest() {
        ModelAliasSuggester suggester = suggester();
        List<ModelAlias> changed = new ArrayList<>();
        for (RawModelKey key : aliasPort.findRawModelsWithoutAlias()) {
            changed.add(suggest(suggester, key));
        }
        for (ModelAlias existing : aliasPort.findByStatuses(List.of(AliasStatus.SUGGESTED, AliasStatus.UNMATCHED))) {
            ModelAlias fresh = suggest(suggester, new RawModelKey(existing.makeRaw(), existing.modelRaw()));
            if (!sameOutcome(existing, fresh)) {
                changed.add(fresh);
            }
        }
        aliasPort.saveAll(changed);
        log.info("Re-ran МВР alias suggestions: {} row(s) changed", changed.size());
        return changed.size();
    }

    @Override
    public GovCoverageView coverage(int months) {
        Window window = window(Math.clamp(months, 1, 60));
        List<RawModelVolume> rows = aliasPort.findWithVolume(null, null, window.from(), window.to(), ALL_ROWS, 0);

        long total = 0;
        long mapped = 0;
        long confirmed = 0;
        List<RawModelVolume> unmapped = new ArrayList<>();
        for (RawModelVolume row : rows) {
            total += row.registrations();
            if (counts(row.status(), row.confidence())) {
                mapped += row.registrations();
                if (row.status() == AliasStatus.CONFIRMED) {
                    confirmed += row.registrations();
                }
            } else if (row.status() != AliasStatus.REJECTED && unmapped.size() < COVERAGE_REVIEW_QUEUE) {
                unmapped.add(row);
            }
        }
        return new GovCoverageView(window.from(), window.to(), total, mapped, pct(mapped, total), pct(confirmed, total), unmapped);
    }

    // ── helpers ─────────────────────────────────────────────────────────────

    private boolean counts(AliasStatus status, double confidence) {
        return status == AliasStatus.CONFIRMED || (status == AliasStatus.SUGGESTED && confidence >= minConfidence);
    }

    private ModelAliasSuggester suggester() {
        Map<String, ModelAliasSuggester.CatalogModel> distinct = new LinkedHashMap<>();
        for (CarGeneration generation : catalog.findAllGenerations()) {
            String key = generation.make().toLowerCase(Locale.ROOT) + "|" + generation.model().toLowerCase(Locale.ROOT);
            distinct.putIfAbsent(key, new ModelAliasSuggester.CatalogModel(generation.make(), generation.model()));
        }
        return new ModelAliasSuggester(distinct.values());
    }

    private static ModelAlias suggest(ModelAliasSuggester suggester, RawModelKey key) {
        return suggester.suggest(key.makeRaw(), key.modelRaw())
                .map(s -> ModelAlias.suggested(key.makeRaw(), key.modelRaw(), s.make(), s.model(), s.method(), s.confidence()))
                .orElseGet(() -> ModelAlias.unmatched(key.makeRaw(), key.modelRaw()));
    }

    private static boolean sameOutcome(ModelAlias a, ModelAlias b) {
        return a.status() == b.status()
                && Objects.equals(a.make(), b.make())
                && Objects.equals(a.model(), b.model())
                && Objects.equals(a.method(), b.method())
                && a.confidence() == b.confidence();
    }

    private record CatalogTarget(String make, String model) {
    }

    /** The catalog's own casing for a make/model typed in any case. */
    private Optional<CatalogTarget> catalogTarget(String make, String model) {
        if (make == null || model == null) {
            return Optional.empty();
        }
        return catalog.findAllGenerations().stream()
                .filter(g -> g.make().equalsIgnoreCase(make.trim()) && g.model().equalsIgnoreCase(model.trim()))
                .findFirst()
                .map(g -> new CatalogTarget(g.make(), g.model()));
    }

    private record Window(LocalDate from, LocalDate to) {
    }

    private Window window(int months) {
        LocalDate latest = queryPort.findLatestMonth().orElse(LocalDate.now(clock).withDayOfMonth(1));
        return new Window(latest.minusMonths(months - 1L), latest);
    }

    private static double pct(long part, long whole) {
        return whole == 0 ? 0 : Math.round(part * 1000.0 / whole) / 10.0;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
