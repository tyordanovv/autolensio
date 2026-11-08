package com.autolendio.autolendio_analytics.adapter.out.scraper;

import com.autolendio.autolendio_analytics.application.dto.scraper.ScraperRunAccepted;
import com.autolendio.autolendio_analytics.application.dto.scraper.StartScrapeRunCommand;
import com.autolendio.autolendio_analytics.application.dto.system.ScraperRunState;
import com.autolendio.autolendio_analytics.application.dto.system.ScraperRunStatus;
import com.autolendio.autolendio_analytics.application.dto.system.ScraperState;
import com.autolendio.autolendio_analytics.domain.exception.system.ScraperBusyException;
import com.autolendio.autolendio_analytics.domain.exception.system.ScraperSelectionNotFoundException;
import com.autolendio.autolendio_analytics.domain.exception.system.ScraperUnavailableException;
import com.autolendio.autolendio_analytics.domain.port.out.system.ScraperMetricsPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.ScraperRunPort;
import com.autolendio.autolendio_analytics.infrastructure.observability.OutboundHttpClients;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
public class ScraperHttpAdapter implements ScraperMetricsPort, ScraperRunPort {

    private static final Logger log = LoggerFactory.getLogger(ScraperHttpAdapter.class);

    /**
     * Deliberately short. Every call here is either a cheap metrics read or the scraper's synchronous
     * "resolve the selection and take the lock" step — the scrape itself is backgrounded on its side.
     * Nothing we do should ever wait on a 2-hour run, and the 5s state publisher must not stall on a
     * wedged scraper.
     */
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(5);

    private final RestClient restClient;
    private final AtomicBoolean reachable = new AtomicBoolean(true);

    // Explicit: the other constructor is a test seam (it takes a builder MockRestServiceServer can
    // bind to), so Spring must be told which one to inject through.
    @Autowired
    public ScraperHttpAdapter(
            @Value("${app.scraper.base-url}") String baseUrl,
            @Value("${app.scraper.token:}") String token,
            OutboundHttpClients httpClients
    ) {
        this(buildClient(httpClients.builder("scraper"), baseUrl, token));
    }

    ScraperHttpAdapter(RestClient.Builder builder) {
        this.restClient = builder.build();
    }

    private static RestClient.Builder buildClient(RestClient.Builder builder, String baseUrl, String token) {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
        requestFactory.setReadTimeout(READ_TIMEOUT);

        builder.baseUrl(baseUrl).requestFactory(requestFactory);

        if (token != null && !token.isBlank()) {
            builder.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }

        return builder;
    }

    // ── ScraperMetricsPort ──────────────────────────────────────────────────

    @Override
    public ScraperState fetchState() {
        try {
            MetricsRaw response = restClient.get()
                    .uri("/metrics")
                    .retrieve()
                    .body(MetricsRaw.class);

            if (reachable.compareAndSet(false, true)) {
                log.info("Scraper is reachable again");
            }
            return response != null ? toState(response) : unreachable();
        } catch (Exception e) {
            // Polled every 5 seconds, so only the change of state is worth a visible log line.
            if (reachable.compareAndSet(true, false)) {
                log.warn("Scraper became unreachable: {}", e.getMessage());
            } else {
                log.debug("Scraper still unreachable: {}", e.getMessage());
            }
            return unreachable();
        }
    }

    // ── ScraperRunPort ──────────────────────────────────────────────────────

    /**
     * Uses {@code exchange} rather than {@code retrieve} because the scraper's refusals carry a body
     * we need (the 409's {@code current_run}, the 400/404's {@code error}) — exchange hands us the
     * response whatever its status, and reads it back through the same converters as a success.
     */
    @Override
    public ScraperRunAccepted startRun(StartScrapeRunCommand command) {
        try {
            return restClient.post()
                    .uri("/run")
                    .body(toPayload(command))
                    .exchange((request, response) -> {
                        if (!response.getStatusCode().is2xxSuccessful()) {
                            throw mapStartError(response);
                        }

                        RunAcceptedRaw accepted = response.bodyTo(RunAcceptedRaw.class);
                        if (accepted == null) {
                            throw new ScraperUnavailableException(
                                    "Scraper accepted the run but returned an empty body");
                        }

                        return new ScraperRunAccepted(
                                accepted.runId(),
                                accepted.endpoints(),
                                accepted.targets() != null ? accepted.targets() : List.of()
                        );
                    });
        } catch (RestClientException e) {
            log.warn("Could not reach the scraper to start a run: {}", e.getMessage());
            throw new ScraperUnavailableException("Scraper is unreachable: " + e.getMessage());
        }
    }

    @Override
    public ScraperRunState fetchRunState() {
        try {
            RunStateRaw response = restClient.get()
                    .uri("/run")
                    .retrieve()
                    .body(RunStateRaw.class);

            return response != null ? toRunState(response) : ScraperRunState.unavailable();
        } catch (Exception e) {
            log.debug("Could not read the scraper's run state: {}", e.getMessage());
            return ScraperRunState.unavailable();
        }
    }

    /**
     * The selection, in the shape the scraper's {@code POST /run} expects. An empty body means "all
     * endpoints", and {@code model} only ever travels with its single {@code make} (the command
     * already guarantees that pairing).
     */
    private Map<String, Object> toPayload(StartScrapeRunCommand command) {
        Map<String, Object> payload = new LinkedHashMap<>();

        if (command.model() != null) {
            payload.put("make", command.makes().getFirst());
            payload.put("model", command.model());
        } else if (!command.isFullRun()) {
            payload.put("makes", command.makes());
        }

        return payload;
    }

    /**
     * Turns the scraper's refusal into ours. The split that matters: 409/404/400 are things the admin
     * can understand and act on, while 401 (bad token) and 503 (manual runs not wired) are our
     * deployment being wrong — those become a 502 rather than being blamed on the caller.
     */
    private RuntimeException mapStartError(RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse response)
            throws IOException {
        HttpStatus status = HttpStatus.resolve(response.getStatusCode().value());

        if (status == null) {
            return new ScraperUnavailableException(
                    "Scraper returned an unexpected status: " + response.getStatusCode());
        }

        return switch (status) {
            case CONFLICT -> {
                log.info("Scrape run refused — the scraper is already running one");
                yield new ScraperBusyException(readCurrentRun(response));
            }
            case NOT_FOUND -> new ScraperSelectionNotFoundException(
                    readError(response, "No active scrape endpoint matches that selection"));
            case BAD_REQUEST -> new IllegalArgumentException(
                    readError(response, "The scraper rejected that selection"));
            case UNAUTHORIZED -> {
                log.error("Scraper rejected our token — check app.scraper.token");
                yield new ScraperUnavailableException("The scraper rejected our credentials");
            }
            case SERVICE_UNAVAILABLE -> {
                log.error("Scraper reports manual runs are not enabled");
                yield new ScraperUnavailableException("Manual runs are not enabled on the scraper");
            }
            default -> new ScraperUnavailableException("Scraper returned " + response.getStatusCode());
        };
    }

    private String readError(RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse response, String fallback) {
        try {
            ErrorRaw error = response.bodyTo(ErrorRaw.class);
            return error != null && error.error() != null ? error.error() : fallback;
        } catch (Exception e) {
            return fallback;
        }
    }

    /** The run that's holding the lock, so the admin sees what they collided with. */
    private ScraperRunState readCurrentRun(RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse response) {
        try {
            BusyRaw busy = response.bodyTo(BusyRaw.class);
            return busy != null && busy.currentRun() != null
                    ? toRunState(busy.currentRun())
                    : ScraperRunState.unavailable();
        } catch (Exception e) {
            log.debug("Could not read the busy response's current_run: {}", e.getMessage());
            return ScraperRunState.unavailable();
        }
    }

    // ── Mapping ─────────────────────────────────────────────────────────────

    private ScraperState toState(MetricsRaw api) {
        ScraperState.LastRun lastRun = api.lastRun() != null
                ? new ScraperState.LastRun(
                        api.lastRun().durationSeconds(),
                        api.lastRun().end(),
                        api.lastRun().error(),
                        api.lastRun().start(),
                        api.lastRun().success())
                : new ScraperState.LastRun(null, null, null, null, false);

        ScraperState.LifetimeStats stats = api.lifetimeStats() != null
                ? new ScraperState.LifetimeStats(
                        api.lifetimeStats().failedRuns(),
                        api.lifetimeStats().successRate(),
                        api.lifetimeStats().successfulRuns(),
                        api.lifetimeStats().totalRuns())
                : new ScraperState.LifetimeStats(0, 0.0, 0, 0);

        boolean healthy = lastRun.success() && api.nextRunScheduled() != null;

        return new ScraperState(
                healthy,
                lastRun,
                stats,
                api.nextRunScheduled(),
                api.latestResults() != null ? api.latestResults() : List.of(),
                api.endpoints() != null ? api.endpoints() : Map.of()
        );
    }

    private ScraperRunState toRunState(RunStateRaw raw) {
        ScraperRunState.Totals totals = raw.totals() != null
                ? new ScraperRunState.Totals(
                        raw.totals().endpoints(),
                        raw.totals().failedEndpoints(),
                        raw.totals().listings(),
                        raw.totals().newListings(),
                        raw.totals().updatedListings())
                : ScraperRunState.Totals.empty();

        List<ScraperRunState.EndpointResult> results = new ArrayList<>();
        if (raw.results() != null) {
            raw.results().stream()
                    .map(r -> new ScraperRunState.EndpointResult(
                            r.endpointId(), r.brand(), r.model(), r.success(), r.listingsCount(),
                            r.newListings(), r.updatedListings(), r.durationSeconds(), r.error()))
                    .forEach(results::add);
        }

        return new ScraperRunState(
                ScraperRunStatus.fromWire(raw.status()),
                raw.runId(),
                raw.targets() != null ? raw.targets() : List.of(),
                raw.startedAt(),
                raw.completedAt(),
                raw.durationSeconds(),
                raw.error(),
                totals,
                List.copyOf(results)
        );
    }

    // ── JSON deserialization targets — mirror the scraper API responses exactly ──

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record MetricsRaw(
            @JsonProperty("last_run")           LastRunRaw lastRun,
            @JsonProperty("lifetime_stats")     LifetimeStatsRaw lifetimeStats,
            @JsonProperty("next_run_scheduled") String nextRunScheduled,
            @JsonProperty("latest_results")     List<Object> latestResults,
            Map<String, Object> endpoints
    ) {
        private record LastRunRaw(
                @JsonProperty("duration_seconds") Double durationSeconds,
                String end,
                String error,
                String start,
                boolean success
        ) {}

        private record LifetimeStatsRaw(
                @JsonProperty("failed_runs")     long failedRuns,
                @JsonProperty("success_rate")    double successRate,
                @JsonProperty("successful_runs") long successfulRuns,
                @JsonProperty("total_runs")      long totalRuns
        ) {}
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record RunAcceptedRaw(
            String status,
            @JsonProperty("run_id") String runId,
            int endpoints,
            List<String> targets
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record RunStateRaw(
            @JsonProperty("run_id")           String runId,
            String status,
            List<String> targets,
            @JsonProperty("started_at")       String startedAt,
            @JsonProperty("completed_at")     String completedAt,
            @JsonProperty("duration_seconds") Double durationSeconds,
            String error,
            TotalsRaw totals,
            List<EndpointResultRaw> results
    ) {
        @JsonIgnoreProperties(ignoreUnknown = true)
        private record TotalsRaw(
                int endpoints,
                @JsonProperty("failed_endpoints") int failedEndpoints,
                int listings,
                @JsonProperty("new_listings")     int newListings,
                @JsonProperty("updated_listings") int updatedListings
        ) {}

        @JsonIgnoreProperties(ignoreUnknown = true)
        private record EndpointResultRaw(
                @JsonProperty("endpoint_id")      String endpointId,
                String brand,
                String model,
                boolean success,
                @JsonProperty("listings_count")   int listingsCount,
                @JsonProperty("new_listings")     int newListings,
                @JsonProperty("updated_listings") int updatedListings,
                @JsonProperty("duration_seconds") Double durationSeconds,
                String error
        ) {}
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record BusyRaw(
            String status,
            @JsonProperty("current_run") RunStateRaw currentRun
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ErrorRaw(String error) {}

    private static ScraperState unreachable() {
        return new ScraperState(
                false,
                new ScraperState.LastRun(null, null, null, null, false),
                new ScraperState.LifetimeStats(0, 0.0, 0, 0),
                null,
                List.of(),
                Map.of()
        );
    }
}
