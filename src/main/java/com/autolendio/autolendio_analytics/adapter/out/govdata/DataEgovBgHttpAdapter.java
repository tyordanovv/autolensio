package com.autolendio.autolendio_analytics.adapter.out.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.SourceDataset;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.RegistrationSourcePort;
import com.autolendio.autolendio_analytics.infrastructure.observability.OutboundHttpClients;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * data.egov.bg, Bulgaria's open-data portal (CKAN-like JSON API, POST everywhere, no key needed).
 *
 * <p>The read timeout is long on purpose: the biggest МВР table (registrations by region, model and fuel)
 * is a ~20 MB JSON document that the portal builds on request. These calls only ever run from the ingest
 * job's own thread, never on a request path.
 */
@Component
@Slf4j
public class DataEgovBgHttpAdapter implements RegistrationSourcePort {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration READ_TIMEOUT = Duration.ofMinutes(3);
    private static final int PAGE_SIZE = 100;
    private static final int MAX_PAGES = 50;
    private static final int ATTEMPTS = 3;
    private static final String REGISTRATION_DATASETS = "Регистрирани ППС";
    private static final DateTimeFormatter PORTAL_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final ZoneId SOFIA = ZoneId.of("Europe/Sofia");
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final RestClient restClient;
    private final long organisationId;

    @Autowired
    public DataEgovBgHttpAdapter(
            @Value("${app.govdata.egov-base-url:https://data.egov.bg/api}") String baseUrl,
            @Value("${app.govdata.mvr-organisation-id:113}") long organisationId,
            OutboundHttpClients httpClients
    ) {
        this(buildClient(httpClients.builder("data.egov.bg"), baseUrl), organisationId);
    }

    DataEgovBgHttpAdapter(RestClient.Builder builder, long organisationId) {
        this.restClient = builder.build();
        this.organisationId = organisationId;
    }

    private static RestClient.Builder buildClient(RestClient.Builder builder, String baseUrl) {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
        requestFactory.setReadTimeout(READ_TIMEOUT);
        return builder.baseUrl(baseUrl).requestFactory(requestFactory);
    }

    @Override
    public List<SourceDataset> listRegistrationDatasets() {
        List<SourceDataset> out = new ArrayList<>();
        int seen = 0;
        for (int page = 1; page <= MAX_PAGES; page++) {
            JsonNode body = post("/listDatasets", Map.of(
                    "criteria", Map.of("org_ids", List.of(organisationId), "locale", "bg"),
                    "records_per_page", PAGE_SIZE,
                    "page_number", page));
            JsonNode datasets = body.path("datasets");
            if (!datasets.isArray() || datasets.isEmpty()) {
                break;
            }
            for (JsonNode dataset : datasets) {
                seen++;
                String name = dataset.path("name").asText("");
                if (name.contains(REGISTRATION_DATASETS)) {
                    out.add(toDataset(dataset));
                }
            }
            if (seen >= body.path("total_records").asInt(Integer.MAX_VALUE)) {
                break;
            }
        }
        return out;
    }

    @Override
    public List<List<String>> fetchTable(String resourceUri) {
        JsonNode data = post("/getResourceData", Map.of("resource_uri", resourceUri)).path("data");
        if (!data.isArray()) {
            throw new IllegalStateException("data.egov.bg returned no table for resource " + resourceUri);
        }
        // Some re-published resources wrap the whole table one level deeper: [[header, row, row, ...]].
        // Read flat, that is a single "row" of arrays, and every cell parses as blank.
        while (data.size() == 1 && data.get(0).isArray() && !data.get(0).isEmpty() && data.get(0).get(0).isArray()) {
            data = data.get(0);
        }
        List<List<String>> rows = new ArrayList<>(data.size());
        for (JsonNode row : data) {
            List<String> cells = new ArrayList<>(row.size());
            for (JsonNode cell : row) {
                cells.add(cell.isNull() ? null : cell.asText());
            }
            rows.add(cells);
        }
        return rows;
    }

    private JsonNode post(String path, Map<String, ?> payload) {
        RuntimeException last = null;
        for (int attempt = 1; attempt <= ATTEMPTS; attempt++) {
            try {
                String raw = restClient.post()
                        .uri(path)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(payload)
                        .retrieve()
                        .body(String.class);
                JsonNode body = MAPPER.readTree(raw == null ? "{}" : raw);
                if (!body.path("success").asBoolean(false)) {
                    throw new IllegalStateException("data.egov.bg " + path + " failed: " + body.path("error"));
                }
                return body;
            } catch (IOException e) {
                last = new IllegalStateException("data.egov.bg " + path + " returned unreadable JSON", e);
            } catch (RuntimeException e) {
                last = e;
            }
            log.warn("data.egov.bg {} attempt {}/{} failed: {}", path, attempt, ATTEMPTS, last.getMessage());
        }
        throw last;
    }

    /** The portal returns a dataset's resources as an object keyed by URI; older records use an array. */
    private static SourceDataset toDataset(JsonNode dataset) {
        List<SourceDataset.SourceResource> resources = new ArrayList<>();
        JsonNode resourceNode = dataset.path("resource");
        if (resourceNode.isObject()) {
            for (Map.Entry<String, JsonNode> entry : resourceNode.properties()) {
                resources.add(new SourceDataset.SourceResource(
                        entry.getValue().path("uri").asText(entry.getKey()), entry.getValue().path("name").asText("")));
            }
        } else if (resourceNode.isArray()) {
            for (JsonNode resource : resourceNode) {
                resources.add(new SourceDataset.SourceResource(resource.path("uri").asText(), resource.path("name").asText("")));
            }
        }
        return new SourceDataset(
                dataset.path("uri").asText(),
                dataset.path("name").asText(""),
                dataset.path("descript").asText(""),
                portalInstant(dataset.path("updated_at").asText(null)),
                resources);
    }

    private static Instant portalInstant(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value, PORTAL_TIME).atZone(SOFIA).toInstant();
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
