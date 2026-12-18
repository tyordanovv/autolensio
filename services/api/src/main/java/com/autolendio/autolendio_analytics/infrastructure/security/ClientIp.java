package com.autolendio.autolendio_analytics.infrastructure.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.web.util.matcher.IpAddressMatcher;

import java.util.List;
import java.util.stream.Stream;

/**
 * The address a request came from, for the anonymous rate limit and the auth logs.
 *
 * <p>In production a request goes Cloudflare → nginx on this server → the API, so the API's peer is
 * nginx on loopback. nginx puts the address it saw in {@code X-Real-IP}, overwriting any the client
 * sent. When that address is Cloudflare's, the client is in {@code CF-Connecting-IP}, which
 * Cloudflare sets itself; when it is not (someone reached the server directly) it is the client.
 * Nothing else is trusted: {@code X-Forwarded-For} starts with whatever the client sent, so keying
 * the rate limit on it gave a client a fresh bucket on every request. A request that reaches the
 * API without nginx (local runs, tests) is its socket peer.
 */
public final class ClientIp {

    /**
     * https://www.cloudflare.com/ips/, as listed on 2026-12-18. A range missing here only means the
     * clients behind it share their Cloudflare edge's rate limit; it never lets one forge an address.
     */
    private static final List<IpAddressMatcher> CLOUDFLARE = Stream.of(
            "173.245.48.0/20", "103.21.244.0/22", "103.22.200.0/22", "103.31.4.0/22",
            "141.101.64.0/18", "108.162.192.0/18", "190.93.240.0/20", "188.114.96.0/20",
            "197.234.240.0/22", "198.41.128.0/17", "162.158.0.0/15", "104.16.0.0/13",
            "104.24.0.0/14", "172.64.0.0/13", "131.0.72.0/22",
            "2400:cb00::/32", "2606:4700::/32", "2803:f800::/32", "2405:b500::/32",
            "2405:8100::/32", "2a06:98c0::/29", "2c0f:f248::/32"
    ).map(IpAddressMatcher::new).toList();

    private static final int MAX_ADDRESS_LENGTH = 45;

    private ClientIp() {
    }

    public static String of(HttpServletRequest request) {
        String peer = request.getRemoteAddr();
        if (!isLoopback(peer)) {
            return peer;
        }
        String seenByProxy = literal(request.getHeader("X-Real-IP"));
        if (seenByProxy == null) {
            return peer;
        }
        if (isCloudflare(seenByProxy)) {
            String client = literal(request.getHeader("CF-Connecting-IP"));
            if (client != null) {
                return client;
            }
        }
        return seenByProxy;
    }

    private static boolean isLoopback(String address) {
        return address != null
                && (address.startsWith("127.") || address.equals("::1") || address.equals("0:0:0:0:0:0:0:1"));
    }

    static boolean isCloudflare(String address) {
        return CLOUDFLARE.stream().anyMatch(range -> {
            try {
                return range.matches(address);
            } catch (IllegalArgumentException notAnAddress) {
                return false;
            }
        });
    }

    /**
     * The header's value if it is written as an IP address, else null. Only digits, hex letters,
     * dots and colons pass, so a host name is never looked up in DNS.
     */
    private static String literal(String header) {
        if (header == null) {
            return null;
        }
        String value = header.trim();
        if (value.isEmpty() || value.length() > MAX_ADDRESS_LENGTH) {
            return null;
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            boolean allowed = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F')
                    || c == '.' || c == ':';
            if (!allowed) {
                return null;
            }
        }
        return value;
    }
}
