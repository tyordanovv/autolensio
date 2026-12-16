package com.autolendio.autolendio_analytics.adapter.out.webapp;

import com.autolendio.autolendio_analytics.domain.model.system.DeployedVersion;
import com.autolendio.autolendio_analytics.domain.port.out.system.WebAppVersionPort;
import com.autolendio.autolendio_analytics.infrastructure.observability.OutboundHttpClients;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Optional;

/**
 * Reads {@code version.json} from a deployed frontend. The apps' nginx falls back to {@code index.html} for a
 * missing file, so "not JSON" means "not stamped yet", the same as a 404.
 */
@Component
@Slf4j
public class WebAppVersionHttpAdapter implements WebAppVersionPort {

    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final RestClient restClient;

    @Autowired
    public WebAppVersionHttpAdapter(OutboundHttpClients httpClients) {
        this(withTimeouts(httpClients.builder("webapp")));
    }

    WebAppVersionHttpAdapter(RestClient.Builder builder) {
        this.restClient = builder.build();
    }

    private static RestClient.Builder withTimeouts(RestClient.Builder builder) {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(TIMEOUT).followRedirects(HttpClient.Redirect.NORMAL).build());
        requestFactory.setReadTimeout(TIMEOUT);
        return builder.requestFactory(requestFactory);
    }

    @Override
    public Optional<DeployedVersion> fetch(String baseUrl) {
        if (baseUrl == null || baseUrl.isBlank()) {
            return Optional.empty();
        }
        try {
            // The query string only defeats a cache between us and nginx (Cloudflare); nginx ignores it.
            String body = restClient.get()
                    .uri(baseUrl.replaceFirst("/+$", "") + "/version.json?t={t}", Instant.now().getEpochSecond())
                    .retrieve()
                    .body(String.class);
            return parse(body);
        } catch (Exception e) {
            log.debug("No version.json at {}: {}", baseUrl, e.getMessage());
            return Optional.empty();
        }
    }

    static Optional<DeployedVersion> parse(String body) {
        if (body == null || !body.stripLeading().startsWith("{")) {
            return Optional.empty();
        }
        try {
            JsonNode root = MAPPER.readTree(body);
            String commit = root.path("commit").asText("");
            if (commit.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(new DeployedVersion(commit, root.path("subject").asText(""),
                    instantOrNull(root.path("builtAt").asText(""))));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private static Instant instantOrNull(String value) {
        try {
            return value.isBlank() ? null : Instant.parse(value);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
