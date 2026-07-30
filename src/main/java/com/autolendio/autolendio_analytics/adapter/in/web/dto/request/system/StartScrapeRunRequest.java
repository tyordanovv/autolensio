package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.system;

import com.autolendio.autolendio_analytics.application.dto.scraper.StartScrapeRunCommand;

import java.util.List;

/**
 * Manual-run selection. Every field is optional — an empty body scrapes every active endpoint.
 *
 * <pre>
 * {}                              all endpoints (~2h)
 * {"make": "BMW"}                 every BMW endpoint
 * {"make": "BMW", "model": "X3"}  exactly one endpoint
 * {"makes": ["BMW", "Audi"]}      several makes
 * {"makes": ["BMW,Audi"]}         comma-separated also works
 * </pre>
 *
 * Matching is case-insensitive. {@code model} requires exactly one {@code make} — enforced by
 * {@link StartScrapeRunCommand}, which rejects the ambiguous combinations with a 400.
 */
public record StartScrapeRunRequest(
        String make,
        String model,
        List<String> makes
) {

    public StartScrapeRunCommand toCommand() {
        return StartScrapeRunCommand.of(make, model, makes);
    }

    /** An absent body is a full run, not a bad request. */
    public static StartScrapeRunRequest empty() {
        return new StartScrapeRunRequest(null, null, null);
    }
}
