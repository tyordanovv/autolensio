package com.autolendio.autolendio_analytics.application.service.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.DimensionCount;
import com.autolendio.autolendio_analytics.application.dto.govdata.EurostatObservation;
import com.autolendio.autolendio_analytics.application.dto.govdata.FleetContextView;
import com.autolendio.autolendio_analytics.application.dto.govdata.MarketOverviewView;
import com.autolendio.autolendio_analytics.application.dto.govdata.ModelCount;
import com.autolendio.autolendio_analytics.application.dto.govdata.ModelMoverView;
import com.autolendio.autolendio_analytics.application.dto.govdata.ModelRegistrationsView;
import com.autolendio.autolendio_analytics.application.dto.govdata.MonthPoint;
import com.autolendio.autolendio_analytics.application.dto.govdata.MonthlyCount;
import com.autolendio.autolendio_analytics.application.dto.govdata.ShareView;
import com.autolendio.autolendio_analytics.domain.model.govdata.RegistrationMeasure;
import com.autolendio.autolendio_analytics.domain.model.govdata.VehicleCondition;
import com.autolendio.autolendio_analytics.domain.port.in.govdata.MarketRegistrationsUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.EurostatObservationPort;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.GovRegistrationQueryPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Official registration numbers as dealers see them: per car model (the analytics page's imports card) and
 * nationally (the market page). Read-only over what {@link GovDataIngestService} stored.
 *
 * <p>These are first registrations, i.e. imports and new cars entering the Bulgarian register. They are not
 * sales: a car changing hands inside Bulgaria never appears here, and no copy built on this view may say
 * "sold".
 */
@Service
public class GovMarketQueryService implements MarketRegistrationsUseCase {

    static final String SOURCE_NOTE = "МВР, data.egov.bg (CC-BY)";
    /** Below this many used registrations in the earlier three months a percentage change is noise. */
    static final int MIN_MOVER_BASE = 60;
    private static final int TOP_MODELS = 15;
    private static final int MOVERS = 8;

    private final GovRegistrationQueryPort queryPort;
    private final EurostatObservationPort eurostat;
    private final double minConfidence;

    public GovMarketQueryService(GovRegistrationQueryPort queryPort, EurostatObservationPort eurostat,
                                 @Value("${app.govdata.alias-auto-min-confidence:0.85}") double minConfidence) {
        this.queryPort = queryPort;
        this.eurostat = eurostat;
        this.minConfidence = minConfidence;
    }

    // ── per model ───────────────────────────────────────────────────────────

    @Override
    public ModelRegistrationsView forModel(String make, String model, int months) {
        Optional<LocalDate> latestMonth = queryPort.findLatestMonth();
        if (latestMonth.isEmpty()) {
            return new ModelRegistrationsView(make, model, null, List.of(), 0, 0, null, null, 0,
                    List.of(), List.of(), List.of(), 0, SOURCE_NOTE);
        }
        LocalDate latest = latestMonth.get();
        int span = Math.clamp(months, 6, 60);
        LocalDate historyFrom = latest.minusMonths(Math.max(span, 24) - 1L);
        LocalDate last12From = latest.minusMonths(11);

        List<MonthlyCount> monthly = queryPort.modelMonthly(make, model, historyFrom, minConfidence);
        long usedLast12 = sum(monthly, VehicleCondition.USED, last12From, latest);
        long newLast12 = sum(monthly, VehicleCondition.NEW, last12From, latest);
        Integer yoy = null;
        if (hasNationalData(historyFrom)) {
            long usedPrev12 = sum(monthly, VehicleCondition.USED, latest.minusMonths(23), latest.minusMonths(12));
            yoy = changePct(usedLast12, usedPrev12, 1);
        }

        List<ModelCount> ranking = queryPort.modelTotals(last12From, latest, VehicleCondition.USED, minConfidence);
        Integer rank = null;
        for (int i = 0; i < ranking.size(); i++) {
            ModelCount row = ranking.get(i);
            if (row.make().equalsIgnoreCase(make) && row.model().equalsIgnoreCase(model)) {
                rank = i + 1;
                break;
            }
        }

        return new ModelRegistrationsView(
                make, model, latest,
                monthPoints(monthly, latest.minusMonths(span - 1L), latest),
                newLast12, usedLast12, yoy, rank, ranking.size(),
                shares(groupFuel(used(queryPort.modelByDimension(make, model, RegistrationMeasure.FUEL, last12From, latest, minConfidence)))),
                sortedByBand(shares(power(used(queryPort.modelByDimension(make, model, RegistrationMeasure.POWER, last12From, latest, minConfidence))))),
                shares(regions(queryPort.modelByDimension(make, model, RegistrationMeasure.REGION, last12From, latest, minConfidence))),
                queryPort.countAliases(make, model, minConfidence),
                SOURCE_NOTE);
    }

    // ── national ────────────────────────────────────────────────────────────

    @Override
    public MarketOverviewView overview(int months) {
        Optional<LocalDate> latestMonth = queryPort.findLatestMonth();
        FleetContextView fleet = fleet();
        if (latestMonth.isEmpty()) {
            return new MarketOverviewView(null, null, List.of(), List.of(), List.of(), List.of(), List.of(), fleet, SOURCE_NOTE);
        }
        LocalDate latest = latestMonth.get();
        int span = Math.clamp(months, 6, 60);
        LocalDate from = latest.minusMonths(span - 1L);

        List<MonthPoint> points = monthPoints(queryPort.nationalMonthly(from), from, latest);
        MonthPoint latestPoint = points.isEmpty() ? null : points.get(points.size() - 1);

        Map<String, Long> ages = new LinkedHashMap<>();
        for (DimensionCount row : queryPort.nationalByDimension(RegistrationMeasure.AGE, latest.minusMonths(11), latest)) {
            ages.merge(row.dimension(), row.registrations(), Long::sum);
        }
        List<ShareView> ageShares = shares(ages);
        ageShares.sort(Comparator.comparingInt(s -> ageOrder(s.label())));

        Map<String, ModelCount> recent = byModel(queryPort.modelTotals(latest.minusMonths(2), latest, VehicleCondition.USED, minConfidence));
        Map<String, ModelCount> prior = byModel(queryPort.modelTotals(latest.minusMonths(5), latest.minusMonths(3), VehicleCondition.USED, minConfidence));
        List<ModelCount> last12 = queryPort.modelTotals(latest.minusMonths(11), latest, VehicleCondition.USED, minConfidence);

        List<ModelMoverView> movers = new ArrayList<>();
        for (ModelCount row : last12) {
            String key = key(row.make(), row.model());
            long r = recent.containsKey(key) ? recent.get(key).registrations() : 0;
            long p = prior.containsKey(key) ? prior.get(key).registrations() : 0;
            movers.add(new ModelMoverView(row.make(), row.model(), r, p, changePct(r, p, MIN_MOVER_BASE), row.registrations()));
        }

        List<ModelMoverView> top = movers.stream().limit(TOP_MODELS).toList();
        Predicate<ModelMoverView> rated = m -> m.changePct() != null;
        List<ModelMoverView> risers = movers.stream().filter(rated).filter(m -> m.changePct() > 0)
                .sorted(Comparator.comparingInt(ModelMoverView::changePct).reversed()).limit(MOVERS).toList();
        List<ModelMoverView> fallers = movers.stream().filter(rated).filter(m -> m.changePct() < 0)
                .sorted(Comparator.comparingInt(ModelMoverView::changePct)).limit(MOVERS).toList();

        return new MarketOverviewView(latest, latestPoint, points, ageShares, top, risers, fallers, fleet, SOURCE_NOTE);
    }

    // ── fleet context (Eurostat) ────────────────────────────────────────────

    private static final Map<String, String> AGE_LABELS = new LinkedHashMap<>();
    private static final Map<String, List<String>> FUEL_GROUPS = new LinkedHashMap<>();

    static {
        AGE_LABELS.put("Y_LT2", "под 2 г.");
        AGE_LABELS.put("Y2-5", "2–5 г.");
        AGE_LABELS.put("Y5-10", "5–10 г.");
        AGE_LABELS.put("Y10-20", "10–20 г.");
        AGE_LABELS.put("Y_GT20", "над 20 г.");
        FUEL_GROUPS.put("Бензин", List.of("PET_X_HYB"));
        FUEL_GROUPS.put("Дизел", List.of("DIE_X_HYB"));
        FUEL_GROUPS.put("Хибрид", List.of("ELC_PET_HYB", "ELC_DIE_HYB"));
        FUEL_GROUPS.put("Plug-in хибрид", List.of("ELC_PET_PI", "ELC_DIE_PI"));
        FUEL_GROUPS.put("Електрически", List.of("ELC"));
        FUEL_GROUPS.put("Газ (LPG/CNG)", List.of("LPG", "GAS"));
    }

    private FleetContextView fleet() {
        List<EurostatObservation> age = eurostat.findByDataset(GovDataIngestService.FLEET_AGE);
        List<EurostatObservation> fuel = eurostat.findByDataset(GovDataIngestService.FLEET_FUEL);
        Optional<String> period = latestBgPeriod(age);
        if (period.isEmpty()) {
            return null;
        }
        String year = period.get();

        List<FleetContextView.FleetShare> ageShares = new ArrayList<>();
        AGE_LABELS.forEach((code, label) -> share(age, "age", List.of(code), year, label).ifPresent(ageShares::add));

        List<FleetContextView.FleetShare> fuelShares = new ArrayList<>();
        String fuelYear = latestBgPeriod(fuel).orElse(year);
        FUEL_GROUPS.forEach((label, codes) -> share(fuel, "mot_nrg", codes, fuelYear, label).ifPresent(fuelShares::add));

        return new FleetContextView(year, ageShares, fuelShares);
    }

    private static Optional<FleetContextView.FleetShare> share(List<EurostatObservation> rows, String dim,
                                                               List<String> codes, String year, String label) {
        Double bg = pctOfTotal(rows, "BG", dim, codes, year);
        if (bg == null) {
            return Optional.empty();
        }
        return Optional.of(new FleetContextView.FleetShare(label, bg, pctOfTotal(rows, "EU27_2020", dim, codes, year)));
    }

    private static Double pctOfTotal(List<EurostatObservation> rows, String geo, String dim, List<String> codes, String year) {
        BigDecimal total = null;
        BigDecimal part = BigDecimal.ZERO;
        boolean any = false;
        for (EurostatObservation row : rows) {
            if (!row.geo().equals(geo) || !row.period().equals(year)) {
                continue;
            }
            String code = seriesCode(row.seriesKey(), dim);
            if ("TOTAL".equals(code)) {
                total = row.value();
            } else if (codes.contains(code)) {
                part = part.add(row.value());
                any = true;
            }
        }
        if (total == null || !any || total.signum() == 0) {
            return null;
        }
        return Math.round(part.doubleValue() * 1000.0 / total.doubleValue()) / 10.0;
    }

    private static String seriesCode(String seriesKey, String dim) {
        for (String part : seriesKey.split(";")) {
            if (part.startsWith(dim + "=")) {
                return part.substring(dim.length() + 1);
            }
        }
        return null;
    }

    private static Optional<String> latestBgPeriod(List<EurostatObservation> rows) {
        return rows.stream().filter(r -> r.geo().equals("BG")).map(EurostatObservation::period).max(Comparator.naturalOrder());
    }

    // ── shaping helpers ─────────────────────────────────────────────────────

    private boolean hasNationalData(LocalDate month) {
        return queryPort.nationalMonthly(month).stream().anyMatch(r -> r.month().equals(month));
    }

    private static long sum(List<MonthlyCount> rows, VehicleCondition condition, LocalDate from, LocalDate to) {
        return rows.stream()
                .filter(r -> r.condition() == condition && !r.month().isBefore(from) && !r.month().isAfter(to))
                .mapToLong(MonthlyCount::registrations)
                .sum();
    }

    /** One point per month in [from, to], zero-filled, so a chart never silently skips a month. */
    private static List<MonthPoint> monthPoints(List<MonthlyCount> rows, LocalDate from, LocalDate to) {
        Map<LocalDate, long[]> byMonth = new LinkedHashMap<>();
        for (LocalDate m = from; !m.isAfter(to); m = m.plusMonths(1)) {
            byMonth.put(m, new long[3]);
        }
        for (MonthlyCount row : rows) {
            long[] counts = byMonth.get(row.month());
            if (counts == null) {
                continue;
            }
            switch (row.condition()) {
                case NEW -> counts[0] += row.registrations();
                case USED -> counts[1] += row.registrations();
                case OTHER -> counts[2] += row.registrations();
                default -> { }
            }
        }
        List<MonthPoint> points = new ArrayList<>();
        byMonth.forEach((month, c) -> points.add(new MonthPoint(month, c[0], c[1], c[2])));
        return points;
    }

    /**
     * Percentage change, or null when the base is below {@code minBase}: a model going from 3 to 9
     * registrations has not "tripled" in any sense a dealer should act on.
     */
    static Integer changePct(long current, long base, long minBase) {
        if (base < Math.max(1, minBase)) {
            return null;
        }
        return (int) Math.round((current - base) * 100.0 / base);
    }

    private static Map<String, Long> used(List<DimensionCount> rows) {
        Map<String, Long> out = new LinkedHashMap<>();
        rows.stream().filter(r -> r.condition() == VehicleCondition.USED)
                .forEach(r -> out.merge(r.dimension(), r.registrations(), Long::sum));
        return out;
    }

    private static Map<String, Long> regions(List<DimensionCount> rows) {
        Map<String, Long> out = new LinkedHashMap<>();
        rows.stream().filter(r -> r.condition() == VehicleCondition.USED || r.condition() == VehicleCondition.NEW)
                .forEach(r -> out.merge(titleCase(r.dimension()), r.registrations(), Long::sum));
        return out;
    }

    /** МВР lists 26 fuel codes; dealers think in six. */
    static Map<String, Long> groupFuel(Map<String, Long> byFuel) {
        Map<String, Long> out = new LinkedHashMap<>();
        byFuel.forEach((fuel, count) -> out.merge(fuelGroup(fuel), count, Long::sum));
        return out;
    }

    static String fuelGroup(String raw) {
        String fuel = raw.toUpperCase(Locale.ROOT);
        if (fuel.contains("ЕЛЕКТРИЧЕСТВО")) return "Хибрид";
        if (fuel.equals("ЕЛЕКТРОДВИГАТЕЛ")) return "Електрически";
        if (fuel.contains("ГАЗ")) return "Газ (LPG/CNG)";
        if (fuel.startsWith("ДИЗЕЛ")) return "Дизел";
        if (fuel.startsWith("БЕНЗИН")) return "Бензин";
        return "Друго";
    }

    private static final Pattern KW = Pattern.compile("(\\d+)");

    private static Map<String, Long> power(Map<String, Long> byBand) {
        Map<String, Long> out = new LinkedHashMap<>();
        byBand.forEach((band, count) -> out.merge(powerLabel(band), count, Long::sum));
        return out;
    }

    /** "от 75 до 110kw" → "75–110 kW", "до 55 kw" → "до 55 kW", "над 245kw" → "над 245 kW". */
    static String powerLabel(String raw) {
        String band = raw.toLowerCase(Locale.ROOT).replace("kw", "").trim();
        Matcher m = KW.matcher(band);
        List<String> numbers = new ArrayList<>();
        while (m.find()) {
            numbers.add(m.group(1));
        }
        if (numbers.size() == 2) return numbers.get(0) + "–" + numbers.get(1) + " kW";
        if (numbers.size() == 1 && band.startsWith("над")) return "над " + numbers.get(0) + " kW";
        if (numbers.size() == 1) return "до " + numbers.get(0) + " kW";
        return raw;
    }

    private static List<ShareView> sortedByBand(List<ShareView> shares) {
        shares.sort(Comparator.comparingInt(s -> {
            Matcher m = KW.matcher(s.label());
            int first = m.find() ? Integer.parseInt(m.group(1)) : Integer.MAX_VALUE;
            return s.label().startsWith("до") ? first - 1 : first;
        }));
        return shares;
    }

    private static List<ShareView> shares(Map<String, Long> counts) {
        long total = counts.values().stream().mapToLong(Long::longValue).sum();
        List<ShareView> out = new ArrayList<>();
        counts.forEach((label, count) -> out.add(new ShareView(label, count,
                total == 0 ? 0 : Math.round(count * 1000.0 / total) / 10.0)));
        out.sort(Comparator.comparingLong(ShareView::registrations).reversed());
        return out;
    }

    private static int ageOrder(String label) {
        String l = label.toLowerCase(Locale.ROOT);
        if (l.startsWith("до 6")) return 0;
        if (l.contains("до 5")) return 1;
        if (l.contains("до 10")) return 2;
        if (l.contains("над 10")) return 3;
        return 4;
    }

    private static Map<String, ModelCount> byModel(List<ModelCount> rows) {
        Map<String, ModelCount> out = new HashMap<>();
        rows.forEach(r -> out.put(key(r.make(), r.model()), r));
        return out;
    }

    private static String key(String make, String model) {
        return make.toLowerCase(Locale.ROOT) + "|" + model.toLowerCase(Locale.ROOT);
    }

    static String titleCase(String value) {
        StringBuilder out = new StringBuilder();
        boolean start = true;
        for (char c : value.toLowerCase(Locale.ROOT).toCharArray()) {
            out.append(start ? Character.toUpperCase(c) : c);
            start = c == ' ';
        }
        return out.toString();
    }
}
