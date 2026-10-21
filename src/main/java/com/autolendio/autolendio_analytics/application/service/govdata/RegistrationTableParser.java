package com.autolendio.autolendio_analytics.application.service.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.RegistrationCell;
import com.autolendio.autolendio_analytics.domain.model.govdata.RegistrationMeasure;
import com.autolendio.autolendio_analytics.domain.model.govdata.VehicleCondition;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Parses МВР's registration tables (data.egov.bg resources) into year-to-date counts per cell.
 *
 * <p>Everything is matched by name, never by position: the resource numbering has changed three times
 * ("Ресурс - 8)", "8)", "10.") and the 2020-21 tables spell their headers differently ("употребявани",
 * mixed case). Only passenger cars (category M1 / "ЛЕК АВТОМОБИЛ") are kept, except in the fuel table,
 * which has no vehicle-type column: that one is only ever read through a mapped car model.
 */
public final class RegistrationTableParser {

    private static final Pattern FIRST_REG = Pattern.compile("първоначално регистрирани ппс в страната по марка, модел и категория");
    private static final Pattern REGION = Pattern.compile("регистрирани ппс по вид, марка, модел и области");
    private static final Pattern POWER = Pattern.compile("по максимална мощност на двигателя");
    private static final Pattern FUEL = Pattern.compile("по области и вид гориво");
    private static final Pattern AGE = Pattern.compile("първоначално регистрирани ппс в страната по категория и възраст");

    private static final String PASSENGER_CAR = "ЛЕК АВТОМОБИЛ";
    private static final String PASSENGER_CATEGORY = "M1";

    private RegistrationTableParser() {
    }

    /** The measure a resource feeds, by its published name; empty for tables we do not ingest. */
    public static Optional<RegistrationMeasure> classify(String resourceName) {
        String name = resourceName == null ? "" : resourceName.toLowerCase(Locale.ROOT);
        if (FIRST_REG.matcher(name).find()) return Optional.of(RegistrationMeasure.FIRST_REG);
        if (REGION.matcher(name).find()) return Optional.of(RegistrationMeasure.REGION);
        if (POWER.matcher(name).find()) return Optional.of(RegistrationMeasure.POWER);
        if (FUEL.matcher(name).find()) return Optional.of(RegistrationMeasure.FUEL);
        if (AGE.matcher(name).find()) return Optional.of(RegistrationMeasure.AGE);
        return Optional.empty();
    }

    /**
     * Year-to-date counts of one table.
     *
     * @param publishedTotal the table's own total row for passenger cars, or -1 when the table has none we can
     *                       compare against (region/power/fuel totals span every vehicle type)
     */
    public record ParsedTable(RegistrationMeasure measure, Map<RegistrationCell, Integer> counts,
                              long publishedTotal, List<String> warnings, boolean usable) {

        ParsedTable(RegistrationMeasure measure, Map<RegistrationCell, Integer> counts, long publishedTotal, List<String> warnings) {
            this(measure, counts, publishedTotal, warnings, true);
        }

        /** A table whose header could not be read. It must be treated as absent, never as "all zeros". */
        static ParsedTable unreadable(RegistrationMeasure measure, String warning) {
            return new ParsedTable(measure, Map.of(), -1, List.of(warning), false);
        }

        public long parsedTotal() {
            return counts.values().stream().mapToLong(Integer::longValue).sum();
        }
    }

    public static ParsedTable parse(RegistrationMeasure measure, List<List<String>> rows) {
        if (rows == null || rows.isEmpty()) {
            return ParsedTable.unreadable(measure, "empty table");
        }
        rows = mergeSplitHeader(rows);
        return switch (measure) {
            case FIRST_REG -> parseFirstRegistrations(rows);
            case REGION, POWER -> parseModelByDimension(measure, rows, true);
            case FUEL -> parseModelByDimension(measure, rows, false);
            case AGE -> parseAge(rows);
        };
    }

    // ── tables ──────────────────────────────────────────────────────────────

    private static ParsedTable parseFirstRegistrations(List<List<String>> rows) {
        List<String> header = rows.get(0);
        int makeCol = column(header, "МАРКА");
        int modelCol = column(header, "МОДЕЛ");
        Map<Integer, VehicleCondition> conditionCols = new HashMap<>();
        for (int i = 0; i < header.size(); i++) {
            SplitHeader split = SplitHeader.of(header.get(i));
            if (split != null && split.condition() != null && PASSENGER_CATEGORY.equals(latinLookalikes(split.prefix()))) {
                conditionCols.put(i, split.condition());
            }
        }

        List<String> warnings = new ArrayList<>();
        if (makeCol < 0 || modelCol < 0 || conditionCols.isEmpty()) {
            warnings.add("first-registration table without make/model/M1 columns: " + header);
            return ParsedTable.unreadable(RegistrationMeasure.FIRST_REG, warnings.get(0));
        }

        Map<RegistrationCell, Integer> counts = new HashMap<>();
        long publishedTotal = -1;
        int badNumbers = 0;
        for (List<String> row : rows.subList(1, rows.size())) {
            String make = cell(row, makeCol);
            if (isTotal(make)) {
                publishedTotal = 0;
                for (int col : conditionCols.keySet()) {
                    publishedTotal += Math.max(0, number(cell(row, col)));
                }
                continue;
            }
            String model = cell(row, modelCol);
            if (make.isEmpty() || model.isEmpty()) {
                continue;
            }
            for (Map.Entry<Integer, VehicleCondition> col : conditionCols.entrySet()) {
                int value = number(cell(row, col.getKey()));
                if (value < 0) {
                    badNumbers++;
                } else if (value > 0) {
                    counts.merge(new RegistrationCell(RegistrationMeasure.FIRST_REG, make, model, col.getValue(), ""), value, Integer::sum);
                }
            }
        }
        if (badNumbers > 0) {
            warnings.add(badNumbers + " unparseable counts in first-registration table");
        }
        ParsedTable table = new ParsedTable(RegistrationMeasure.FIRST_REG, counts, publishedTotal, warnings);
        if (publishedTotal >= 0 && !withinTolerance(table.parsedTotal(), publishedTotal)) {
            warnings.add("first-registration rows sum to " + table.parsedTotal() + " but the published total is " + publishedTotal);
        }
        return table;
    }

    /**
     * Wide tables keyed by make/model with one "&lt;dimension&gt;-нови" / "&lt;dimension&gt;-употр." column pair per
     * region, power band or fuel. Rows are summed when the same make/model repeats (the fuel table repeats it
     * once per region).
     */
    private static ParsedTable parseModelByDimension(RegistrationMeasure measure, List<List<String>> rows,
                                                     boolean filterPassengerCars) {
        List<String> header = rows.get(0);
        int typeCol = column(header, "ВИД МПС") >= 0 ? column(header, "ВИД МПС") : column(header, "ВИД");
        int makeCol = column(header, "МАРКА");
        int modelCol = column(header, "МОДЕЛ");
        Map<Integer, SplitHeader> dimensionCols = new HashMap<>();
        for (int i = 0; i < header.size(); i++) {
            SplitHeader split = SplitHeader.of(header.get(i));
            if (split != null && split.condition() != null && !isTotal(split.prefix())) {
                dimensionCols.put(i, split);
            }
        }

        List<String> warnings = new ArrayList<>();
        if (makeCol < 0 || modelCol < 0 || dimensionCols.isEmpty() || (filterPassengerCars && typeCol < 0)) {
            warnings.add(measure + " table without the expected columns: " + header);
            return ParsedTable.unreadable(measure, warnings.get(0));
        }

        Map<RegistrationCell, Integer> counts = new HashMap<>();
        for (List<String> row : rows.subList(1, rows.size())) {
            if (filterPassengerCars && !PASSENGER_CAR.equals(cyrillicLookalikes(cell(row, typeCol)))) {
                continue;
            }
            String make = cell(row, makeCol);
            String model = cell(row, modelCol);
            if (make.isEmpty() || model.isEmpty() || isTotal(make) || isTotal(cell(row, 0))) {
                continue;
            }
            for (Map.Entry<Integer, SplitHeader> col : dimensionCols.entrySet()) {
                int value = number(cell(row, col.getKey()));
                if (value > 0) {
                    SplitHeader split = col.getValue();
                    counts.merge(new RegistrationCell(measure, make, model, split.condition(), split.prefix()), value, Integer::sum);
                }
            }
        }
        return new ParsedTable(measure, counts, -1, warnings);
    }

    private static ParsedTable parseAge(List<List<String>> rows) {
        List<String> header = rows.get(0);
        int ageCol = column(header, "ВЪЗРАСТ");
        int categoryCol = column(header, "КАТЕГОРИЯ");
        int countCol = column(header, "БРОЙ");
        if (ageCol < 0 || categoryCol < 0 || countCol < 0) {
            return ParsedTable.unreadable(RegistrationMeasure.AGE, "age table without the expected columns: " + header);
        }

        Map<RegistrationCell, Integer> counts = new HashMap<>();
        for (List<String> row : rows.subList(1, rows.size())) {
            if (!PASSENGER_CATEGORY.equals(latinLookalikes(cell(row, categoryCol)))) {
                continue;
            }
            String age = cell(row, ageCol).toLowerCase(Locale.ROOT);
            int value = number(cell(row, countCol));
            if (!age.isEmpty() && value > 0) {
                counts.merge(new RegistrationCell(RegistrationMeasure.AGE, "", "", VehicleCondition.ALL, age), value, Integer::sum);
            }
        }
        return new ParsedTable(RegistrationMeasure.AGE, counts, -1, List.of());
    }

    // ── helpers ─────────────────────────────────────────────────────────────

    private static final java.util.Set<String> CONDITION_WORDS = java.util.Set.of("НОВИ", "УПОТР.", "УПОТР", "УПОТРЕБЯВАНИ", "ДРУГИ");

    /**
     * Some 2021 tables split the header over two rows: categories on the first ("L1, L1, L1, …, M1, M1, M1")
     * and new/used/other on the second. Folds them into the usual single "M1-нови" form.
     */
    static List<List<String>> mergeSplitHeader(List<List<String>> rows) {
        if (rows.size() < 2) {
            return rows;
        }
        List<String> first = rows.get(0);
        List<String> second = rows.get(1);
        long conditionCells = second.stream()
                .filter(c -> c != null && CONDITION_WORDS.contains(c.trim().toUpperCase(Locale.ROOT)))
                .count();
        if (conditionCells < 3) {
            return rows;
        }
        List<String> merged = new ArrayList<>(first.size());
        for (int i = 0; i < first.size(); i++) {
            String top = first.get(i) == null ? "" : first.get(i).trim();
            String bottom = i < second.size() && second.get(i) != null ? second.get(i).trim() : "";
            merged.add(CONDITION_WORDS.contains(bottom.toUpperCase(Locale.ROOT)) ? top + "-" + bottom : top);
        }
        List<List<String>> out = new ArrayList<>(rows.size() - 1);
        out.add(merged);
        out.addAll(rows.subList(2, rows.size()));
        return out;
    }

    /** A "&lt;prefix&gt;-&lt;new|used|other&gt;" header, split at its last hyphen. */
    private record SplitHeader(String prefix, VehicleCondition condition) {

        static SplitHeader of(String rawHeader) {
            if (rawHeader == null) {
                return null;
            }
            String header = rawHeader.trim();
            int dash = header.lastIndexOf('-');
            if (dash <= 0) {
                return null;
            }
            String prefix = header.substring(0, dash).trim();
            String suffix = header.substring(dash + 1).trim().toUpperCase(Locale.ROOT);
            VehicleCondition condition = switch (suffix) {
                case "НОВИ" -> VehicleCondition.NEW;
                case "УПОТР.", "УПОТР", "УПОТРЕБЯВАНИ" -> VehicleCondition.USED;
                case "ДРУГИ" -> VehicleCondition.OTHER;
                default -> null;
            };
            return new SplitHeader(prefix, condition);
        }
    }

    private static int column(List<String> header, String name) {
        for (int i = 0; i < header.size(); i++) {
            String h = header.get(i);
            if (h != null && cyrillicLookalikes(h.trim()).equals(name)) {
                return i;
            }
        }
        return -1;
    }

    private static String cell(List<String> row, int index) {
        if (index < 0 || index >= row.size() || row.get(index) == null) {
            return "";
        }
        return row.get(index).trim().replaceAll("\\s+", " ");
    }

    /** Non-negative count, 0 for blank, -1 for anything unparseable. */
    static int number(String value) {
        if (value == null || value.isBlank()) {
            return 0;
        }
        try {
            return Integer.parseInt(value.replaceAll("[\\s\\u00A0]", ""));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static boolean isTotal(String value) {
        String v = cyrillicLookalikes(value);
        return v.equals("ОБЩО") || v.equals("ВСИЧКО") || v.equals("ВСИЧКИ");
    }

    private static boolean withinTolerance(long parsed, long published) {
        return published == 0 ? parsed == 0 : Math.abs(parsed - published) <= Math.max(5, published * 0.005);
    }

    private static final String LATIN = "ABCEHKMOPTXY";
    private static final String CYRILLIC = "АВСЕНКМОРТХУ";

    /**
     * Uppercases and maps Latin letters that look Cyrillic to their Cyrillic twins. МВР's own total row
     * is spelled "BCИЧKO" in one table, with a Latin B, C and K.
     */
    static String cyrillicLookalikes(String value) {
        StringBuilder out = new StringBuilder();
        for (char c : value.trim().toUpperCase(Locale.ROOT).toCharArray()) {
            int i = LATIN.indexOf(c);
            out.append(i >= 0 ? CYRILLIC.charAt(i) : c);
        }
        return out.toString();
    }

    /** The reverse, for category codes ("М1" typed with a Cyrillic М reads as M1). */
    static String latinLookalikes(String value) {
        StringBuilder out = new StringBuilder();
        for (char c : value.trim().toUpperCase(Locale.ROOT).toCharArray()) {
            int i = CYRILLIC.indexOf(c);
            out.append(i >= 0 ? LATIN.charAt(i) : c);
        }
        return out.toString();
    }
}
