package com.autolendio.autolendio_analytics.infrastructure.observability;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import com.autolendio.autolendio_analytics.domain.port.in.admin.TeamAlertUseCase;
import com.autolendio.autolendio_analytics.support.LogCapture;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.HandlerMapping;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RequestLoggingFilterTest {

    private static final FilterChain OK = (request, response) -> ((HttpServletResponse) response).setStatus(200);

    private final RequestLoggingFilter filter = new RequestLoggingFilter(Duration.ofMinutes(1));
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private LogCapture logs;

    @BeforeEach
    void capture() {
        logs = LogCapture.of(RequestLoggingFilter.class);
    }

    @AfterEach
    void release() {
        logs.close();
        MDC.clear();
    }

    @Test
    void logsMethodPathStatusDurationAndUser() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/cars/Honda/Accord");
        request.setAttribute(RequestLoggingFilter.USER_ID_ATTRIBUTE, "user-1");

        filter.doFilter(request, response, OK);

        ILoggingEvent event = onlyEvent();
        assertEquals(Level.INFO, event.getLevel());
        assertTrue(event.getFormattedMessage()
                        .matches("method=GET path=/api/cars/Honda/Accord status=200 durationMs=\\d+ user=user-1"),
                event.getFormattedMessage());
    }

    @Test
    @SuppressWarnings("unchecked")
    void countsA5xxForTheTeamChatByItsLoggedPath() throws Exception {
        TeamAlertUseCase alerts = mock(TeamAlertUseCase.class);
        ObjectProvider<TeamAlertUseCase> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(alerts);
        RequestLoggingFilter alerting = new RequestLoggingFilter(Duration.ofMinutes(1), provider);
        MDC.put("traceId", "trace-1");
        try {
            MockHttpServletRequest failing = new MockHttpServletRequest("POST", "/api/public/email-tracking/secret/click");
            alerting.doFilter(failing, new MockHttpServletResponse(), (req, res) -> {
                req.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/api/public/email-tracking/{token}/click");
                ((HttpServletResponse) res).setStatus(503);
            });
            alerting.doFilter(new MockHttpServletRequest("GET", "/api/cars"), new MockHttpServletResponse(), OK);
        } finally {
            MDC.remove("traceId");
        }

        verify(alerts).serverError("POST", "/api/public/email-tracking/{token}/click", 503, "trace-1");
        verify(alerts, never()).serverError(anyString(), org.mockito.ArgumentMatchers.eq("/api/cars"), anyInt(), anyString());
    }

    @Test
    void reportsRequestsWithoutAUserAsAnonymous() throws Exception {
        filter.doFilter(new MockHttpServletRequest("POST", "/api/auth/login"), response, OK);

        assertTrue(onlyEvent().getFormattedMessage().endsWith("user=anonymous"));
    }

    @Test
    void neverLogsTheQueryString() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/public/email-preferences");
        request.setQueryString("token=secret-token");

        filter.doFilter(request, response, OK);

        assertFalse(onlyEvent().getFormattedMessage().contains("secret-token"));
    }

    @Test
    void logsARouteWithATokenVariableAsItsPattern() throws Exception {
        MockHttpServletRequest request =
                new MockHttpServletRequest("POST", "/api/public/email-tracking/secret-token/click");
        FilterChain routed = (req, res) -> req.setAttribute(
                HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/api/public/email-tracking/{token}/click");

        filter.doFilter(request, response, routed);

        String message = onlyEvent().getFormattedMessage();
        assertTrue(message.contains("path=/api/public/email-tracking/{token}/click"), message);
        assertFalse(message.contains("secret-token"), message);
    }

    @Test
    void putsTheTraceIdOnTheResponse() throws Exception {
        MDC.put("traceId", "abc123");

        filter.doFilter(new MockHttpServletRequest("GET", "/api/users/me"), response, OK);

        assertEquals("abc123", response.getHeader(RequestLoggingFilter.TRACE_ID_HEADER));
    }

    @Test
    void omitsTheTraceHeaderWhenThereIsNoTrace() throws Exception {
        filter.doFilter(new MockHttpServletRequest("GET", "/api/users/me"), response, OK);

        assertNull(response.getHeader(RequestLoggingFilter.TRACE_ID_HEADER));
    }

    @Test
    void logsServerErrorsAtWarn() throws Exception {
        FilterChain failing = (request, res) -> ((HttpServletResponse) res).setStatus(502);

        filter.doFilter(new MockHttpServletRequest("POST", "/api/admin/scraper/run"), response, failing);

        assertEquals(Level.WARN, onlyEvent().getLevel());
    }

    @Test
    void logsClientErrorsAtInfo() throws Exception {
        FilterChain rejected = (request, res) -> ((HttpServletResponse) res).setStatus(404);

        filter.doFilter(new MockHttpServletRequest("GET", "/api/nope"), response, rejected);

        assertEquals(Level.INFO, onlyEvent().getLevel());
    }

    @Test
    void logsSlowRequestsAtWarn() throws Exception {
        RequestLoggingFilter everythingIsSlow = new RequestLoggingFilter(Duration.ZERO);

        everythingIsSlow.doFilter(new MockHttpServletRequest("GET", "/api/cars"), response, OK);

        assertEquals(Level.WARN, onlyEvent().getLevel());
    }

    @Test
    void keepsTheTrackingPixelAtDebug() throws Exception {
        filter.doFilter(new MockHttpServletRequest("GET", "/api/public/email-tracking/some-token"), response, OK);

        assertEquals(Level.DEBUG, onlyEvent().getLevel());
    }

    @Test
    void reportsAnExceptionFromTheChainAsA500AndRethrowsIt() {
        ServletException failure = new ServletException("boom");
        FilterChain throwing = (request, res) -> {
            throw failure;
        };

        ServletException thrown = assertThrows(ServletException.class,
                () -> filter.doFilter(new MockHttpServletRequest("GET", "/api/cars"), response, throwing));

        assertSame(failure, thrown);
        ILoggingEvent event = onlyEvent();
        assertEquals(Level.WARN, event.getLevel());
        assertTrue(event.getFormattedMessage().contains("status=500"), event.getFormattedMessage());
    }

    @Test
    void skipsHealthChecksPreflightsAndWebSockets() throws Exception {
        filter.doFilter(new MockHttpServletRequest("GET", "/actuator/health"), new MockHttpServletResponse(),
                new MockFilterChain());
        filter.doFilter(new MockHttpServletRequest("OPTIONS", "/api/cars"), new MockHttpServletResponse(),
                new MockFilterChain());
        filter.doFilter(new MockHttpServletRequest("GET", "/ws/info"), new MockHttpServletResponse(),
                new MockFilterChain());

        assertTrue(logs.events().isEmpty());
    }

    private ILoggingEvent onlyEvent() {
        assertEquals(1, logs.events().size(), () -> "logged: " + logs.events());
        return logs.events().getFirst();
    }
}
