package com.autolendio.autolendio_analytics.infrastructure.observability;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.event.Level;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

import java.io.IOException;
import java.util.concurrent.TimeUnit;
import java.util.function.UnaryOperator;

/**
 * One line per outbound HTTP call. Reads log at DEBUG because the system-state publisher polls the scraper
 * every 5 seconds; every other call does real work and logs at INFO. Only the path is logged, never headers
 * (the scraper token), query strings or bodies. A service that carries a secret in the path itself (Telegram's
 * {@code /bot<token>/}) passes a mask that rewrites it before the line is written. Deciding whether a failure
 * matters is left to the adapters.
 */
@RequiredArgsConstructor
@Slf4j
final class OutboundCallLogger implements ClientHttpRequestInterceptor {

    private final String service;
    private final UnaryOperator<String> pathMask;

    OutboundCallLogger(String service) {
        this(service, UnaryOperator.identity());
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {
        long startNanos = System.nanoTime();
        try {
            ClientHttpResponse response = execution.execute(request, body);
            write(request, response.getStatusCode().value(), startNanos);
            return response;
        } catch (IOException e) {
            write(request, e.getClass().getSimpleName(), startNanos);
            throw e;
        }
    }

    private void write(HttpRequest request, Object status, long startNanos) {
        Level level = HttpMethod.GET.equals(request.getMethod()) ? Level.DEBUG : Level.INFO;
        log.atLevel(level).log("service={} method={} path={} status={} durationMs={}",
                service, request.getMethod(), pathMask.apply(request.getURI().getPath()), status,
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos));
    }
}
