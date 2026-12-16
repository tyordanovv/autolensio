package com.autolendio.autolendio_analytics.infrastructure.observability;

import io.micrometer.observation.ObservationRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.function.UnaryOperator;

/**
 * The starting point for every outbound HTTP client, so each one carries the current trace (W3C
 * {@code traceparent}) and logs its calls the same way.
 */
@Component
@RequiredArgsConstructor
public class OutboundHttpClients {

    private final ObservationRegistry observationRegistry;

    /** @param service short name of the remote system, used as the {@code service=} field in the log line */
    public RestClient.Builder builder(String service) {
        return builder(service, UnaryOperator.identity());
    }

    /**
     * For a service that carries a secret in the URL path: {@code pathMask} rewrites the path before it is
     * logged. Only the log line changes; the request goes out as built.
     */
    public RestClient.Builder builder(String service, UnaryOperator<String> pathMask) {
        return RestClient.builder()
                .observationRegistry(observationRegistry)
                .requestInterceptor(new OutboundCallLogger(service, pathMask));
    }
}
