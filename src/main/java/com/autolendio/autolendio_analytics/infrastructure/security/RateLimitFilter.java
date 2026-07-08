package com.autolendio.autolendio_analytics.infrastructure.security;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.ErrorResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.security.CustomUserDetails;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

@Component
@Slf4j
public class RateLimitFilter extends OncePerRequestFilter {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Value("${app.rate-limit.ip.capacity:20}")
    private int ipCapacity;

    @Value("${app.rate-limit.ip.refill-per-minute:20}")
    private int ipRefillPerMinute;

    @Value("${app.rate-limit.user.capacity:100}")
    private int userCapacity;

    @Value("${app.rate-limit.user.refill-per-minute:100}")
    private int userRefillPerMinute;

    private final ConcurrentHashMap<String, Bucket> ipBuckets = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Bucket> userBuckets = new ConcurrentHashMap<>();

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String method = request.getMethod();
        String path = request.getRequestURI();
        // Email-tracking pixels arrive in bursts from shared proxy IPs (Gmail/Apple image
        // proxies) — rate limiting them would silently drop open events for bulk sends.
        return "OPTIONS".equalsIgnoreCase(method)
                || path.startsWith("/actuator")
                || path.startsWith("/api/public/email-tracking/");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean isAuthenticated = auth != null
                && auth.isAuthenticated()
                && !(auth instanceof AnonymousAuthenticationToken)
                && auth.getPrincipal() instanceof CustomUserDetails;

        Bucket bucket;
        String rateLimitKey;

        if (isAuthenticated) {
            rateLimitKey = ((CustomUserDetails) auth.getPrincipal()).getEmail();
            bucket = userBuckets.computeIfAbsent(rateLimitKey, k -> buildUserBucket());
        } else {
            rateLimitKey = resolveClientIp(request);
            bucket = ipBuckets.computeIfAbsent(rateLimitKey, k -> buildIpBucket());
        }

        ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
        if (probe.isConsumed()) {
            response.addHeader("X-RateLimit-Remaining", String.valueOf(probe.getRemainingTokens()));
            filterChain.doFilter(request, response);
        } else {
            long retryAfterSeconds = probe.getNanosToWaitForRefill() / 1_000_000_000L;
            log.warn("Rate limit exceeded: key={}, type={}, method={}, path={}, retryAfterSeconds={}",
                    rateLimitKey,
                    isAuthenticated ? "user" : "ip",
                    request.getMethod(),
                    request.getRequestURI(),
                    retryAfterSeconds);
            sendRateLimitResponse(response, retryAfterSeconds);
        }
    }

    private void sendRateLimitResponse(HttpServletResponse response, long retryAfterSeconds) throws IOException {
        response.setStatus(429);
        response.setContentType("application/json");
        response.addHeader("X-RateLimit-Remaining", "0");
        response.addHeader("Retry-After", String.valueOf(retryAfterSeconds));
        OBJECT_MAPPER.writeValue(
                response.getWriter(),
                ErrorResponse.of("RATE_LIMIT_EXCEEDED",
                        "Too many requests. Please retry after " + retryAfterSeconds + " seconds.")
        );
    }

    private Bucket buildIpBucket() {
        return Bucket.builder()
                .addLimit(Bandwidth.builder()
                        .capacity(ipCapacity)
                        .refillGreedy(ipRefillPerMinute, Duration.ofMinutes(1))
                        .build())
                .build();
    }

    private Bucket buildUserBucket() {
        return Bucket.builder()
                .addLimit(Bandwidth.builder()
                        .capacity(userCapacity)
                        .refillGreedy(userRefillPerMinute, Duration.ofMinutes(1))
                        .build())
                .build();
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
