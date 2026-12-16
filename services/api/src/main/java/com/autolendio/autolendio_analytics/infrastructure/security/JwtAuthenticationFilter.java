package com.autolendio.autolendio_analytics.infrastructure.security;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.ErrorResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.security.CustomUserDetails;
import com.autolendio.autolendio_analytics.adapter.in.web.security.CustomUserDetailsService;
import com.autolendio.autolendio_analytics.domain.port.in.auth.RecordUserActivityUseCase;
import com.autolendio.autolendio_analytics.infrastructure.exception.JwtAuthenticationException;
import com.autolendio.autolendio_analytics.infrastructure.observability.RequestLoggingFilter;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    /** Request attribute holding the access token's session id (null for tokens from before sessions). */
    public static final String SESSION_ID_ATTRIBUTE = JwtAuthenticationFilter.class.getName() + ".sessionId";

    private final JwtTokenProvider jwtTokenProvider;
    private final CustomUserDetailsService userDetailsService;
    private final RecordUserActivityUseCase recordUserActivityUseCase;

    /**
     * Refresh and sign-out authenticate with the refresh token in their body. An access token sent
     * along (usually an expired one: that is why the app is refreshing) must not answer them with a
     * 401 before they run.
     */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return "/api/auth/refresh".equals(path) || "/api/auth/logout".equals(path);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        String authHeader = request.getHeader("Authorization");

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(7);
        String ip = resolveClientIp(request);
        String method = request.getMethod();
        String path = request.getRequestURI();

        try {
            Claims claims = jwtTokenProvider.validateAndGetClaims(token);
            String email = claims.getSubject();

            CustomUserDetails userDetails = (CustomUserDetails) userDetailsService.loadUserByUsername(email);

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(
                            userDetails,
                            null,
                            userDetails.getAuthorities()
                    );

            authentication.setDetails(
                    new WebAuthenticationDetailsSource().buildDetails(request)
            );

            SecurityContextHolder.getContext().setAuthentication(authentication);
            recordUserActivityUseCase.recordActivity(userDetails.getUserId());
            request.setAttribute(RequestLoggingFilter.USER_ID_ATTRIBUTE, userDetails.getUserId());
            request.setAttribute(SESSION_ID_ATTRIBUTE, claims.get(JwtTokenProvider.SESSION_ID_CLAIM, String.class));

            log.debug("JWT authenticated: email={}, plan={}, ip={}, method={}, path={}",
                    userDetails.getEmail(), userDetails.getPlanType(), ip, method, path);

        } catch (JwtAuthenticationException ex) {
            switch (ex.getMessage()) {
                case "JWT_EXPIRED" -> log.warn(
                        "JWT expired: ip={}, method={}, path={}", ip, method, path);
                case "JWT_INVALID" -> log.warn(
                        "JWT invalid: ip={}, method={}, path={}", ip, method, path);
                default -> log.warn(
                        "JWT error: reason={}, ip={}, method={}, path={}", ex.getMessage(), ip, method, path);
            }
            handleAuthenticationError(response, ex);
            return;
        } catch (Exception ex) {
            log.error("Unexpected JWT processing error: ip={}, method={}, path={}", ip, method, path, ex);
            handleAuthenticationError(response,
                    new JwtAuthenticationException("JWT_ERROR", ex));
            return;
        }

        // Outside the try: a failure further down the chain is not a token problem, and must not be
        // logged as one or answered with a 401.
        filterChain.doFilter(request, response);
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private void handleAuthenticationError(
            HttpServletResponse response,
            JwtAuthenticationException ex
    ) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json");

        var errorResponse = ErrorResponse.of(
                ex.getMessage(),
                switch (ex.getMessage()) {
                    case "JWT_EXPIRED" -> "Token has expired";
                    case "JWT_INVALID" -> "Token is invalid";
                    default -> "Authentication token error";
                }
        );

        response.getWriter().write(new com.fasterxml.jackson.databind.ObjectMapper()
                .writeValueAsString(errorResponse)
        );
    }
}