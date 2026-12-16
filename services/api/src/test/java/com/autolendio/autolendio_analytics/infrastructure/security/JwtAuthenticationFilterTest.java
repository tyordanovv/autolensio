package com.autolendio.autolendio_analytics.infrastructure.security;

import com.autolendio.autolendio_analytics.adapter.in.web.security.CustomUserDetails;
import com.autolendio.autolendio_analytics.adapter.in.web.security.CustomUserDetailsService;
import com.autolendio.autolendio_analytics.domain.model.auth.UserSubscriptionPlan;
import com.autolendio.autolendio_analytics.domain.port.in.auth.RecordUserActivityUseCase;
import com.autolendio.autolendio_analytics.infrastructure.exception.JwtAuthenticationException;
import com.autolendio.autolendio_analytics.infrastructure.observability.RequestLoggingFilter;
import com.autolendio.autolendio_analytics.support.LogCapture;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock private JwtTokenProvider jwtTokenProvider;
    @Mock private CustomUserDetailsService userDetailsService;
    @Mock private RecordUserActivityUseCase recordUserActivityUseCase;
    @Mock private FilterChain chain;
    @InjectMocks private JwtAuthenticationFilter filter;

    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/users/me");
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @BeforeEach
    void bearerToken() {
        request.addHeader("Authorization", "Bearer some-token");
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private Claims tokenIsValid() {
        Claims claims = mock(Claims.class);
        when(claims.getSubject()).thenReturn("dealer@example.com");
        when(jwtTokenProvider.validateAndGetClaims("some-token")).thenReturn(claims);
        when(userDetailsService.loadUserByUsername("dealer@example.com")).thenReturn(CustomUserDetails.builder()
                .userId("user-1")
                .email("dealer@example.com")
                .authorities(List.of())
                .subscriptionPlan(mock(UserSubscriptionPlan.class))
                .build());
        return claims;
    }

    @Test
    void recordsTheUserForTheRequestLog() throws Exception {
        tokenIsValid();

        filter.doFilter(request, response, chain);

        assertEquals("user-1", request.getAttribute(RequestLoggingFilter.USER_ID_ATTRIBUTE));
        verify(chain).doFilter(any(), any());
    }

    @Test
    void passesTheAccessTokensSessionIdOn() throws Exception {
        when(tokenIsValid().get(JwtTokenProvider.SESSION_ID_CLAIM, String.class)).thenReturn("session-1");

        filter.doFilter(request, response, chain);

        assertEquals("session-1", request.getAttribute(JwtAuthenticationFilter.SESSION_ID_ATTRIBUTE));
    }

    /** The app refreshes because its access token expired; the filter must not answer that with a 401. */
    @Test
    void leavesRefreshAndSignOutToTheirController() throws Exception {
        for (String path : List.of("/api/auth/refresh", "/api/auth/logout")) {
            MockHttpServletRequest sessionRequest = new MockHttpServletRequest("POST", path);
            sessionRequest.addHeader("Authorization", "Bearer expired-token");
            MockHttpServletResponse sessionResponse = new MockHttpServletResponse();

            filter.doFilter(sessionRequest, sessionResponse, chain);

            assertEquals(200, sessionResponse.getStatus(), path);
            verify(chain).doFilter(sessionRequest, sessionResponse);
        }
        verify(jwtTokenProvider, never()).validateAndGetClaims(any());
    }

    @Test
    void aFailureFurtherDownTheChainIsNotReportedAsATokenProblem() throws Exception {
        tokenIsValid();
        ServletException failure = new ServletException("controller blew up");
        doThrow(failure).when(chain).doFilter(any(), any());

        try (LogCapture logs = LogCapture.of(JwtAuthenticationFilter.class)) {
            ServletException thrown = assertThrows(ServletException.class,
                    () -> filter.doFilter(request, response, chain));

            assertSame(failure, thrown);
            assertEquals(200, response.getStatus(), "must not be answered as an authentication failure");
            assertTrue(logs.visibleMessages().isEmpty(), logs.visibleMessages()::toString);
        }
    }

    @Test
    void anInvalidTokenIsStillRejected() throws Exception {
        when(jwtTokenProvider.validateAndGetClaims("some-token")).thenThrow(new JwtAuthenticationException("JWT_INVALID"));

        filter.doFilter(request, response, chain);

        assertEquals(401, response.getStatus());
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void anUnexpectedErrorWhileAuthenticatingIsStillRejected() throws Exception {
        when(jwtTokenProvider.validateAndGetClaims("some-token")).thenThrow(new IllegalStateException("db down"));

        filter.doFilter(request, response, chain);

        assertEquals(401, response.getStatus());
        verify(chain, never()).doFilter(any(), any());
    }
}
