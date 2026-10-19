package com.autolendio.autolendio_analytics.domain.port.in.lifecycle;

/** Reminds verified dealers with an empty garage to connect their mobile.bg storefront. */
public interface SendStorefrontNudgesUseCase {
    void sendStorefrontNudges();
}
