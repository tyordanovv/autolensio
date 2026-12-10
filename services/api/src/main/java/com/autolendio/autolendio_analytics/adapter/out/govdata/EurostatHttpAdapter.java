package com.autolendio.autolendio_analytics.adapter.out.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.EurostatObservation;
import com.autolendio.autolendio_analytics.domain.port.out.govdata.EurostatSourcePort;
import com.autolendio.autolendio_analytics.infrastructure.observability.OutboundHttpClients;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriBuilder;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Eurostat's dissemination API, which answers in JSON-stat 2.0: one flat value array addressed by a
 * row-major index over the dimensions listed in {@code id}/{@code size}.
 */
@Component
public class EurostatHttpAdapter implements EurostatSourcePort {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(60);
    private static final Set<String> CONSTANT_DIMENSIONS = Set.of("freq", "unit");
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final RestClient restClient;

    @Autowired
    public EurostatHttpAdapter(
            @Value("${app.govdata.eurostat-base-url:https://ec.europa.eu/eurostat/api/dissemination/statistics/1.0/data}") String baseUrl,
            OutboundHttpClients httpClients
    ) {
        this(buildClient(httpClients.builder("eurostat"), baseUrl));
    }

    EurostatHttpAdapter(RestClient.Builder builder) {
        this.restClient = builder.build();
    }

    private static RestClient.Builder buildClient(RestClient.Builder builder, String baseUrl) {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
        requestFactory.setReadTimeout(READ_TIMEOUT);
        return builder.baseUrl(baseUrl).requestFactory(requestFactory);
    }

    @Override
    public List<EurostatObservation> fetch(String dataset, Map<String, List<String>> filters) {
        String raw = restClient.get()
                .uri(builder -> withFilters(builder.path("/{dataset}"), filters).queryParam("lang", "EN").build(dataset))
                .retrieve()
                .body(String.class);
        try {
            return parse(dataset, MAPPER.readTree(raw == null ? "{}" : raw));
        } catch (IOException e) {
            throw new IllegalStateException("Eurostat returned unreadable JSON for " + dataset, e);
        }
    }

    private static UriBuilder withFilters(UriBuilder builder, Map<String, List<String>> filters) {
        filters.forEach((dimension, values) -> values.forEach(v -> builder.queryParam(dimension, v)));
        return builder;
    }

    static List<EurostatObservation> parse(String dataset, JsonNode root) {
        if (root.has("error") && !root.path("error").isEmpty()) {
            throw new IllegalStateException("Eurostat error for " + dataset + ": " + root.path("error"));
        }
        JsonNode ids = root.path("id");
        JsonNode sizes = root.path("size");
        int dims = ids.size();
        String[] dimension = new String[dims];
        int[] size = new int[dims];
        List<Map<Integer, String>> codeAt = new ArrayList<>();
        List<Map<String, String>> labelOf = new ArrayList<>();
        for (int d = 0; d < dims; d++) {
            dimension[d] = ids.get(d).asText();
            size[d] = sizes.get(d).asInt();
            JsonNode category = root.path("dimension").path(dimension[d]).path("category");
            Map<Integer, String> codes = new HashMap<>();
            for (Map.Entry<String, JsonNode> e : category.path("index").properties()) {
                codes.put(e.getValue().asInt(), e.getKey());
            }
            Map<String, String> labels = new HashMap<>();
            for (Map.Entry<String, JsonNode> e : category.path("label").properties()) {
                labels.put(e.getKey(), e.getValue().asText().strip());
            }
            codeAt.add(codes);
            labelOf.add(labels);
        }

        int[] stride = new int[dims];
        for (int d = dims - 1, s = 1; d >= 0; d--) {
            stride[d] = s;
            s *= size[d];
        }

        List<EurostatObservation> out = new ArrayList<>();
        for (Map.Entry<String, JsonNode> entry : root.path("value").properties()) {
            if (!entry.getValue().isNumber()) {
                continue;
            }
            int flat = Integer.parseInt(entry.getKey());
            String geo = null;
            String period = null;
            Map<String, String> key = new TreeMap<>();
            List<String> labels = new ArrayList<>();
            for (int d = 0; d < dims; d++) {
                String code = codeAt.get(d).get((flat / stride[d]) % size[d]);
                switch (dimension[d]) {
                    case "geo" -> geo = code;
                    case "time" -> period = code;
                    default -> {
                        key.put(dimension[d], code);
                        if (!CONSTANT_DIMENSIONS.contains(dimension[d])) {
                            labels.add(labelOf.get(d).getOrDefault(code, code));
                        }
                    }
                }
            }
            if (geo == null || period == null) {
                continue;
            }
            StringBuilder seriesKey = new StringBuilder();
            key.forEach((dim, code) -> seriesKey.append(seriesKey.isEmpty() ? "" : ";").append(dim).append('=').append(code));
            out.add(new EurostatObservation(dataset, geo, seriesKey.toString(), String.join(" / ", labels), period,
                    new BigDecimal(entry.getValue().asText())));
        }
        return out;
    }
}
