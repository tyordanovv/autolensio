package com.autolendio.autolendio_analytics.adapter.out.scraper;

import com.autolendio.autolendio_analytics.domain.exception.system.ScraperUnavailableException;
import com.autolendio.autolendio_analytics.domain.port.out.car.StorefrontScrapePort;
import com.autolendio.autolendio_analytics.infrastructure.observability.OutboundHttpClients;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Drives the scraper's dealer storefront import endpoints. A sibling of {@link ScraperHttpAdapter}
 * rather than an addition to it: these calls do real work on the scraper side (paginating a
 * storefront, fetching detail pages), so they need a much longer read timeout than the cheap
 * metrics/run-trigger calls that adapter makes.
 */
@Component
public class DealerImportScraperAdapter implements StorefrontScrapePort {

    private static final Logger log = LoggerFactory.getLogger(DealerImportScraperAdapter.class);

    // Worst case: a 30-page storefront scan (~1-2s/page) or a 10-listing import batch
    // (detail fetch + politeness delay per listing) - both bounded, but far longer than the
    // 5s used for ScraperHttpAdapter's cheap reads.
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(180);

    private final RestClient restClient;

    // Explicit: the other constructor is a test seam (it takes a builder MockRestServiceServer can
    // bind to), so Spring must be told which one to inject through.
    @Autowired
    public DealerImportScraperAdapter(
            @Value("${app.scraper.base-url}") String baseUrl,
            @Value("${app.scraper.token:}") String token,
            OutboundHttpClients httpClients
    ) {
        this(buildClient(httpClients.builder("scraper"), baseUrl, token));
    }

    DealerImportScraperAdapter(RestClient.Builder builder) {
        this.restClient = builder.build();
    }

    private static RestClient.Builder buildClient(RestClient.Builder builder, String baseUrl, String token) {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
        requestFactory.setReadTimeout(READ_TIMEOUT);

        builder.baseUrl(baseUrl).requestFactory(requestFactory);

        // The scraper's dealer-import routes check X-Auth-Token (monitoring/api.py), not the
        // Authorization: Bearer header ScraperHttpAdapter sends.
        if (token != null && !token.isBlank()) {
            builder.defaultHeader("X-Auth-Token", token);
        }

        return builder;
    }

    @Override
    public StorefrontScan scan(String storefrontUrl) {
        try {
            return restClient.post()
                    .uri("/storefront/scan")
                    .body(Map.of("url", storefrontUrl))
                    .exchange((request, response) -> {
                        if (!response.getStatusCode().is2xxSuccessful()) {
                            throw mapError(response);
                        }

                        ScanRaw raw = response.bodyTo(ScanRaw.class);
                        if (raw == null) {
                            throw new ScraperUnavailableException("Scraper returned an empty storefront scan");
                        }

                        return toScan(raw);
                    });
        } catch (RestClientException e) {
            log.warn("Could not reach the scraper to scan storefront '{}': {}", storefrontUrl, e.getMessage());
            throw new ScraperUnavailableException("Scraper is unreachable: " + e.getMessage());
        }
    }

    @Override
    public List<OfferImportOutcome> importOffers(List<StorefrontListing> listings) {
        try {
            List<Map<String, Object>> payload = listings.stream().map(this::toListingPayload).toList();

            return restClient.post()
                    .uri("/offers/import")
                    .body(Map.of("listings", payload))
                    .exchange((request, response) -> {
                        if (!response.getStatusCode().is2xxSuccessful()) {
                            throw mapError(response);
                        }

                        ImportRaw raw = response.bodyTo(ImportRaw.class);
                        if (raw == null || raw.results() == null) {
                            throw new ScraperUnavailableException("Scraper returned an empty import result");
                        }

                        return raw.results().stream().map(this::toOutcome).toList();
                    });
        } catch (RestClientException e) {
            log.warn("Could not reach the scraper to import offers: {}", e.getMessage());
            throw new ScraperUnavailableException("Scraper is unreachable: " + e.getMessage());
        }
    }

    @Override
    public List<String> markDelisted(List<String> platformIds) {
        try {
            return restClient.post()
                    .uri("/offers/mark-delisted")
                    .body(Map.of("platform_ids", platformIds))
                    .exchange((request, response) -> {
                        if (!response.getStatusCode().is2xxSuccessful()) {
                            throw mapError(response);
                        }

                        MarkDelistedRaw raw = response.bodyTo(MarkDelistedRaw.class);
                        return raw != null && raw.updated() != null ? raw.updated() : List.<String>of();
                    });
        } catch (RestClientException e) {
            log.warn("Could not reach the scraper to mark offers delisted: {}", e.getMessage());
            throw new ScraperUnavailableException("Scraper is unreachable: " + e.getMessage());
        }
    }

    @Override
    public void refreshOffer(String platformId, String url, String make, String model) {
        try {
            RefreshRaw raw = restClient.post()
                    .uri("/offers/{platformId}/refresh", platformId)
                    .body(Map.of("url", url, "make", make, "model", model))
                    .exchange((request, response) -> {
                        if (!response.getStatusCode().is2xxSuccessful()) {
                            throw mapError(response);
                        }

                        return response.bodyTo(RefreshRaw.class);
                    });

            if (raw == null || !"refreshed".equals(raw.status())) {
                String message = raw != null && raw.error() != null ? raw.error() : "Scraper returned an empty refresh result";
                throw new ScraperUnavailableException(message);
            }
        } catch (RestClientException e) {
            log.warn("Could not reach the scraper to refresh offer '{}': {}", platformId, e.getMessage());
            throw new ScraperUnavailableException("Scraper is unreachable: " + e.getMessage());
        }
    }

    private Map<String, Object> toListingPayload(StorefrontListing listing) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("platform_id", listing.platformId());
        payload.put("url", listing.url());
        payload.put("title", listing.title());
        payload.put("price_eur", listing.priceEur());
        payload.put("km", listing.km());
        payload.put("reserved", listing.reserved());
        return payload;
    }

    private StorefrontScan toScan(ScanRaw raw) {
        List<StorefrontListing> listings = raw.listings() == null ? List.of() : raw.listings().stream()
                .map(l -> new StorefrontListing(l.platformId(), l.url(), l.title(), l.priceEur(), l.km(), l.photoUrl(),
                        Boolean.TRUE.equals(l.reserved())))
                .toList();

        // A scraper predating 'complete' only knew about truncation, so fall back to that.
        boolean complete = raw.complete() != null ? raw.complete() : !raw.truncated();
        return new StorefrontScan(raw.storefrontUrl(), raw.pages(), raw.truncated(), complete, listings);
    }

    private OfferImportOutcome toOutcome(ResultRaw raw) {
        return new OfferImportOutcome(
                raw.platformId(), OfferImportStatus.fromWire(raw.status()), raw.make(), raw.model(), raw.error());
    }

    /**
     * 400/401/503/5xx map the same way ScraperHttpAdapter's mapStartError does: a bad request is the
     * caller's mistake, everything else is our deployment being wrong and surfaces as unavailable.
     */
    private RuntimeException mapError(RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse response)
            throws IOException {
        HttpStatus status = HttpStatus.resolve(response.getStatusCode().value());

        if (status == null) {
            return new ScraperUnavailableException(
                    "Scraper returned an unexpected status: " + response.getStatusCode());
        }

        return switch (status) {
            case BAD_REQUEST -> new IllegalArgumentException(readError(response, "The scraper rejected that request"));
            case UNAUTHORIZED -> new ScraperUnavailableException("The scraper rejected our credentials");
            case SERVICE_UNAVAILABLE -> new ScraperUnavailableException("Dealer import is not enabled on the scraper");
            case BAD_GATEWAY -> new ScraperUnavailableException(readError(response, "Could not reach the storefront"));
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

    // ── JSON deserialization targets — mirror the scraper API responses exactly ──

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ScanRaw(
            @JsonProperty("storefront_url") String storefrontUrl,
            int pages,
            boolean truncated,
            Boolean complete,
            List<ListingRaw> listings
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ListingRaw(
            @JsonProperty("platform_id") String platformId,
            String url,
            String title,
            @JsonProperty("price_eur") BigDecimal priceEur,
            Integer km,
            @JsonProperty("photo_url") String photoUrl,
            Boolean reserved
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ImportRaw(List<ResultRaw> results) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ResultRaw(
            @JsonProperty("platform_id") String platformId,
            String status,
            String make,
            String model,
            String error
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record MarkDelistedRaw(List<String> updated) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record RefreshRaw(
            @JsonProperty("platform_id") String platformId,
            String status,
            String error
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ErrorRaw(String error) {}
}
