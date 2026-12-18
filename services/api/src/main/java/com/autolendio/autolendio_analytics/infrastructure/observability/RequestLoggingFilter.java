package com.autolendio.autolendio_analytics.infrastructure.observability;

import com.autolendio.autolendio_analytics.domain.port.in.admin.TeamAlertUseCase;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.slf4j.event.Level;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * One log line per HTTP request, and the trace id on the response, so a failure someone reports can be
 * found in the logs. A 5xx is also counted for the team chat's error alert ({@link TeamAlertUseCase}).
 *
 * <p>Ordered just inside {@code ServerHttpObservationFilter} (HIGHEST_PRECEDENCE + 1), where the trace is
 * already open, and outside Spring Security, so requests the security chain rejects are logged too.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 2)
@Slf4j
public class RequestLoggingFilter extends OncePerRequestFilter {

    public static final String TRACE_ID_HEADER = "X-Trace-Id";

    /**
     * Set by {@code JwtAuthenticationFilter}: this filter logs after the security chain has unwound, when the
     * security context is already cleared.
     */
    public static final String USER_ID_ATTRIBUTE = RequestLoggingFilter.class.getName() + ".userId";

    private static final String TRACE_ID_MDC_KEY = "traceId";
    private static final String TRACKING_PIXEL_PREFIX = "/api/public/email-tracking/";

    private final long slowRequestMillis;
    /** Looked up per 5xx rather than injected: filters are built before most of the application. */
    private final ObjectProvider<TeamAlertUseCase> alerts;

    @Autowired
    public RequestLoggingFilter(
            @Value("${app.observability.slow-request-threshold:3s}") Duration slowRequestThreshold,
            ObjectProvider<TeamAlertUseCase> alerts
    ) {
        this.slowRequestMillis = slowRequestThreshold.toMillis();
        this.alerts = alerts;
    }

    RequestLoggingFilter(Duration slowRequestThreshold) {
        this(slowRequestThreshold, null);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return "OPTIONS".equalsIgnoreCase(request.getMethod())
                || path.startsWith("/actuator")
                || path.startsWith("/ws");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String traceId = MDC.get(TRACE_ID_MDC_KEY);
        if (traceId != null) {
            response.setHeader(TRACE_ID_HEADER, traceId);
        }

        long startNanos = System.nanoTime();
        boolean completed = false;
        try {
            chain.doFilter(request, response);
            completed = true;
        } finally {
            // An exception that got this far has no response yet; the container will answer it with a 500.
            int status = completed ? response.getStatus() : HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
            logRequest(request, status, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos));
            if (status >= 500) {
                reportServerError(request, status, traceId);
            }
        }
    }

    private void reportServerError(HttpServletRequest request, int status, String traceId) {
        TeamAlertUseCase alertUseCase = alerts == null ? null : alerts.getIfAvailable();
        if (alertUseCase != null) {
            alertUseCase.serverError(request.getMethod(), loggablePath(request), status, traceId);
        }
    }

    private void logRequest(HttpServletRequest request, int status, long durationMs) {
        Object user = request.getAttribute(USER_ID_ATTRIBUTE);
        log.atLevel(levelFor(request, status, durationMs)).log("method={} path={} status={} durationMs={} user={}",
                request.getMethod(), loggablePath(request), status, durationMs, user != null ? user : "anonymous");
    }

    private Level levelFor(HttpServletRequest request, int status, long durationMs) {
        if (status >= 500 || durationMs >= slowRequestMillis) {
            return Level.WARN;
        }
        // Mail clients and their image proxies fetch the open pixel in bursts after every campaign.
        boolean trackingPixel = "GET".equalsIgnoreCase(request.getMethod())
                && request.getRequestURI().startsWith(TRACKING_PIXEL_PREFIX);
        return trackingPixel ? Level.DEBUG : Level.INFO;
    }

    /**
     * The path as requested, minus anything secret: query strings are never logged (verification, password
     * reset and unsubscribe links carry their tokens there), and a route with a {@code {token}} variable logs
     * as its pattern.
     */
    private static String loggablePath(HttpServletRequest request) {
        Object route = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        return route != null && route.toString().contains("{token}") ? route.toString() : request.getRequestURI();
    }
}
