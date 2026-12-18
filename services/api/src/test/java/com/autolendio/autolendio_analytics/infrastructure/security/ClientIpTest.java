package com.autolendio.autolendio_analytics.infrastructure.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientIpTest {

    private static final String CLOUDFLARE_EDGE = "172.70.42.7";
    private static final String CLIENT = "85.130.12.34";

    /** A request as nginx on this server forwards it: peer loopback, X-Real-IP what nginx saw. */
    private static MockHttpServletRequest viaNginx(String seenByNginx) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("127.0.0.1");
        request.addHeader("X-Real-IP", seenByNginx);
        return request;
    }

    @Test
    void takesTheClientCloudflareNamesWhenTheRequestCameThroughCloudflare() {
        MockHttpServletRequest request = viaNginx(CLOUDFLARE_EDGE);
        request.addHeader("CF-Connecting-IP", CLIENT);

        assertEquals(CLIENT, ClientIp.of(request));
    }

    @Test
    void ignoresXForwardedForWhichTheClientWritesItself() {
        MockHttpServletRequest request = viaNginx(CLOUDFLARE_EDGE);
        request.addHeader("CF-Connecting-IP", CLIENT);
        request.addHeader("X-Forwarded-For", "1.2.3.4, " + CLIENT + ", " + CLOUDFLARE_EDGE);

        assertEquals(CLIENT, ClientIp.of(request));
    }

    @Test
    void ignoresCfConnectingIpFromAClientThatReachedTheServerDirectly() {
        MockHttpServletRequest request = viaNginx(CLIENT);
        request.addHeader("CF-Connecting-IP", "1.2.3.4");

        assertEquals(CLIENT, ClientIp.of(request));
    }

    @Test
    void ignoresEveryHeaderWhenThePeerIsNotTheLocalProxy() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(CLIENT);
        request.addHeader("X-Real-IP", "1.2.3.4");
        request.addHeader("CF-Connecting-IP", "5.6.7.8");
        request.addHeader("X-Forwarded-For", "9.9.9.9");

        assertEquals(CLIENT, ClientIp.of(request));
    }

    @Test
    void fallsBackToTheEdgeWhenCloudflareSentNoClientAddress() {
        assertEquals(CLOUDFLARE_EDGE, ClientIp.of(viaNginx(CLOUDFLARE_EDGE)));
    }

    @Test
    void usesThePeerWithoutAProxyHeader() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("127.0.0.1");

        assertEquals("127.0.0.1", ClientIp.of(request));
    }

    @Test
    void refusesHeaderValuesThatAreNotAddresses() {
        MockHttpServletRequest request = viaNginx(CLOUDFLARE_EDGE);
        request.addHeader("CF-Connecting-IP", "evil.example.com");

        assertEquals(CLOUDFLARE_EDGE, ClientIp.of(request));
    }

    @Test
    void acceptsIpv6Clients() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("0:0:0:0:0:0:0:1");
        request.addHeader("X-Real-IP", "2a06:98c1:3120::7");
        request.addHeader("CF-Connecting-IP", "2a01:5a8:300::42");

        assertEquals("2a01:5a8:300::42", ClientIp.of(request));
    }

    @Test
    void knowsCloudflaresRanges() {
        assertTrue(ClientIp.isCloudflare("104.21.75.99"));
        assertTrue(ClientIp.isCloudflare("2606:4700:3030::6815:4b63"));
        assertFalse(ClientIp.isCloudflare(CLIENT));
        assertFalse(ClientIp.isCloudflare("not-an-address"));
    }
}
