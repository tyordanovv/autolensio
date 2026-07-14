package com.autolendio.autolendio_analytics.application.dto.scraper;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * A manual-run selection, normalized to the one shape the scraper understands.
 *
 * <p>An empty {@code makes} means "every active endpoint" — a full run (~139 endpoints, 1.5-2h).
 * Matching is case-insensitive on the scraper's side, so we only trim and de-duplicate here; we do
 * not touch casing.
 */
public record StartScrapeRunCommand(
        List<String> makes,
        String model
) {

    public StartScrapeRunCommand {
        makes = normalize(makes);
        model = blankToNull(model);

        if (model != null && makes.size() != 1) {
            throw new IllegalArgumentException("'model' requires exactly one 'make'");
        }
    }

    /**
     * Builds a selection from the three fields the API accepts, merging the singular {@code make}
     * into the {@code makes} list so downstream code only deals with one of them.
     */
    public static StartScrapeRunCommand of(String make, String model, List<String> makes) {
        List<String> merged = Stream.concat(
                make != null ? Stream.of(make) : Stream.empty(),
                makes != null ? makes.stream() : Stream.empty()
        ).toList();

        return new StartScrapeRunCommand(merged, model);
    }

    /** True when nothing was selected — i.e. every active endpoint gets scraped. */
    public boolean isFullRun() {
        return makes.isEmpty();
    }

    /**
     * Splits on commas (the scraper accepts {@code "BMW,Audi"} as well as a JSON array, and so do
     * we), trims, drops blanks, and de-duplicates case-insensitively while keeping the caller's
     * casing and order.
     */
    private static List<String> normalize(List<String> raw) {
        if (raw == null) {
            return List.of();
        }

        Map<String, String> byLowercase = new LinkedHashMap<>();
        raw.stream()
                .filter(Objects::nonNull)
                .flatMap(value -> Arrays.stream(value.split(",")))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .forEach(value -> byLowercase.putIfAbsent(value.toLowerCase(), value));

        return List.copyOf(byLowercase.values());
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
