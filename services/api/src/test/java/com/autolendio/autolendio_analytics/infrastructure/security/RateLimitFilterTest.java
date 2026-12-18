package com.autolendio.autolendio_analytics.infrastructure.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RateLimitFilterTest {

    private RateLimitFilter filter;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        filter = new RateLimitFilter();
        ReflectionTestUtils.setField(filter, "ipCapacity", 2);
        ReflectionTestUtils.setField(filter, "ipRefillPerMinute", 2);
        ReflectionTestUtils.setField(filter, "userCapacity", 100);
        ReflectionTestUtils.setField(filter, "userRefillPerMinute", 100);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private int login(String cfConnectingIp, String forwardedFor) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/login");
        request.setRemoteAddr("127.0.0.1");
        request.addHeader("X-Real-IP", "172.70.42.7");
        request.addHeader("CF-Connecting-IP", cfConnectingIp);
        request.addHeader("X-Forwarded-For", forwardedFor + ", " + cfConnectingIp);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response.getStatus();
    }

    @Test
    void aClientCannotEscapeItsLimitByChangingXForwardedFor() throws Exception {
        assertEquals(200, login("85.130.12.34", "10.0.0.1"));
        assertEquals(200, login("85.130.12.34", "10.0.0.2"));
        assertEquals(429, login("85.130.12.34", "10.0.0.3"));
    }

    @Test
    void clientsBehindTheSameCloudflareEdgeHaveTheirOwnLimits() throws Exception {
        assertEquals(200, login("85.130.12.34", "10.0.0.1"));
        assertEquals(200, login("85.130.12.34", "10.0.0.1"));
        assertEquals(200, login("85.130.12.35", "10.0.0.1"));
    }
}
